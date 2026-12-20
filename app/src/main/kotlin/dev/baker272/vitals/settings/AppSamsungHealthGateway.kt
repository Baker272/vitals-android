package dev.baker272.vitals.settings

import android.app.Activity
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.data.samsunghealth.SamsungHealthAvailability
import dev.baker272.vitals.data.samsunghealth.SamsungHealthSource
import dev.baker272.vitals.data.samsunghealth.SamsungTier
import dev.baker272.vitals.feature.settings.samsung.SamsungHealthGateway
import dev.baker272.vitals.feature.settings.samsung.SamsungHealthStatus
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/** Samsung Health Data SDK implementation of the Settings gateway. Lives in `:app`, which may depend on the data source. */
class AppSamsungHealthGateway @Inject constructor(private val source: SamsungHealthSource) : SamsungHealthGateway {
    override val bodyHistoryEnabled: Boolean = SamsungTier.bodyHistoryEnabled

    override suspend fun status(): SamsungHealthStatus = when (source.availability()) {
        SamsungHealthAvailability.AVAILABLE ->
            if (source.grantedTypes().isEmpty()) SamsungHealthStatus.NOT_CONNECTED else SamsungHealthStatus.CONNECTED

        SamsungHealthAvailability.NOT_INSTALLED -> SamsungHealthStatus.NOT_INSTALLED

        SamsungHealthAvailability.UPDATE_REQUIRED -> SamsungHealthStatus.UPDATE_REQUIRED

        SamsungHealthAvailability.UNAVAILABLE,
        SamsungHealthAvailability.NOT_BUILT,
        SamsungHealthAvailability.DISABLED -> SamsungHealthStatus.UNAVAILABLE
    }

    override suspend fun requestAccess(activity: Activity): SamsungHealthStatus {
        // Samsung's own consent screen. A failure here is the same as not connecting, so it never throws into the UI.
        @Suppress("TooGenericExceptionCaught")
        try {
            source.requestReadAccess(activity)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Falls through to the status check below.
        }
        return status()
    }
}

/** Binds the Samsung Health gateway in every build type. The source behind it is a no-op unless Tier 2 is built in. */
@Module
@InstallIn(SingletonComponent::class)
abstract class SamsungGatewayModule {
    @Binds
    abstract fun gateway(impl: AppSamsungHealthGateway): SamsungHealthGateway
}
