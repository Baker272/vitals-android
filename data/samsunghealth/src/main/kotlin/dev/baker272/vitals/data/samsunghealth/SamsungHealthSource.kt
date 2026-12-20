package dev.baker272.vitals.data.samsunghealth

/** Why Tier 2 can or cannot be used right now. */
enum class SamsungHealthAvailability {
    /** This build does not contain the Samsung Health Data SDK. Public CI builds are always like this. */
    NOT_BUILT,

    /** The SDK is built in but the gated capability is switched off. Nothing calls the SDK. */
    DISABLED,

    /** Samsung Health is not installed on this phone. */
    NOT_INSTALLED,

    /** Samsung Health must be updated before it can share data. */
    UPDATE_REQUIRED,

    /** Samsung Health is installed but cannot share data right now, for example because it is disabled or not set up. */
    UNAVAILABLE,

    AVAILABLE
}

/**
 * Tier 2: read-only access to data stored by Samsung Health through the Samsung Health Data SDK.
 *
 * Implementations only ever read. They request read access only, never call the SDK's insert, update or delete
 * functions, and never log values. `scripts/check-samsung-reads-only.sh` enforces the first two in CI.
 */
interface SamsungHealthSource {
    /** Whether Tier 2 can be used. Never throws. */
    suspend fun availability(): SamsungHealthAvailability
}

/** The source used when the SDK is not built in or the capability is switched off. It never touches the SDK. */
class NoOpSamsungHealthSource(private val reason: SamsungHealthAvailability) : SamsungHealthSource {
    init {
        require(reason == SamsungHealthAvailability.NOT_BUILT || reason == SamsungHealthAvailability.DISABLED) {
            "A no-op source is either not built or disabled"
        }
    }

    override suspend fun availability(): SamsungHealthAvailability = reason
}
