package dev.baker272.vitals.data.samsunghealth

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Provides the Tier 2 source, which stays a no-op unless the SDK is built in and the capability is switched on. */
@Module
@InstallIn(SingletonComponent::class)
object SamsungHealthModule {
    /** The Tier 2 source for this build. */
    @Provides
    @Singleton
    fun samsungHealthSource(@ApplicationContext context: Context): SamsungHealthSource =
        select(enabled = BuildConfig.SAMSUNG_HEALTH_ENABLED, sdkPresent = BuildConfig.SAMSUNG_SDK_PRESENT) { SamsungSdk.create(context) }

    /** The gate: the switch is checked first, so a disabled build never creates anything that touches the SDK. */
    internal fun select(enabled: Boolean, sdkPresent: Boolean, create: () -> SamsungHealthSource): SamsungHealthSource = when {
        !enabled -> NoOpSamsungHealthSource(SamsungHealthAvailability.DISABLED)
        !sdkPresent -> NoOpSamsungHealthSource(SamsungHealthAvailability.NOT_BUILT)
        else -> create()
    }
}
