package dev.baker272.vitals.data.samsunghealth

import com.samsung.android.sdk.health.data.HealthDataStore
import com.samsung.android.sdk.health.data.error.ErrorCode
import com.samsung.android.sdk.health.data.error.HealthDataException
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.DataTypes
import kotlin.coroutines.cancellation.CancellationException

/**
 * Tier 2 source backed by the Samsung Health Data SDK. Read-only. Errors keep only their category, never their message.
 *
 * @param store creates the SDK store; only called when the capability is switched on.
 */
internal class SdkSamsungHealthSource(private val store: () -> HealthDataStore) : SamsungHealthSource {
    @Suppress("TooGenericExceptionCaught") // Any SDK failure becomes a calm availability state; cancellation is rethrown.
    override suspend fun availability(): SamsungHealthAvailability = try {
        // Asking which read access is granted connects to Samsung Health without showing any screen.
        store().getGrantedPermissions(setOf(Permission.of(DataTypes.STEPS, AccessType.READ)))
        SamsungHealthAvailability.AVAILABLE
    } catch (e: CancellationException) {
        throw e
    } catch (e: HealthDataException) {
        when (e.errorCode) {
            ErrorCode.ERR_PLATFORM_NOT_INSTALLED -> SamsungHealthAvailability.NOT_INSTALLED
            ErrorCode.ERR_OLD_VERSION_PLATFORM -> SamsungHealthAvailability.UPDATE_REQUIRED
            else -> SamsungHealthAvailability.UNAVAILABLE
        }
    } catch (_: Exception) {
        SamsungHealthAvailability.UNAVAILABLE
    }
}
