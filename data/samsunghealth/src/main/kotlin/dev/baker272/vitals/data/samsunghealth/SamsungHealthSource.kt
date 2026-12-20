package dev.baker272.vitals.data.samsunghealth

import android.app.Activity
import dev.baker272.vitals.data.samsunghealth.mapper.SamsungPoint
import java.time.Instant
import java.time.LocalDate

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

    /** Data types whose read access the owner has granted. Empty when Tier 2 cannot be used. */
    suspend fun grantedTypes(): Set<SamsungDataType>

    /** Shows Samsung Health's consent screen for read access to every [SamsungDataType]. Returns the granted types. */
    suspend fun requestReadAccess(activity: Activity): Set<SamsungDataType>

    /** Data points of [type] with a start in `[start, end)`, reduced to [SamsungPoint]s. Empty without read access. */
    suspend fun readPoints(type: SamsungDataType, start: Instant, end: Instant): List<SamsungPoint>

    /** Daily totals of an aggregate-only [type] for each local day in [days]. A day with no total maps to null or is absent. */
    suspend fun readDailyTotals(type: SamsungDataType, days: ClosedRange<LocalDate>): Map<LocalDate, Double?>
}

/**
 * The Samsung Health data types Tier 2 reads, and nothing else (W8 review of the Tier 2 mapper proposal). Read access is
 * requested for exactly these. Exercise, heart rate, steps and other types Health Connect already provides are not read.
 */
enum class SamsungDataType {
    ENERGY_SCORE,
    SLEEP,
    SKIN_TEMPERATURE,
    FLOORS_CLIMBED,
    ACTIVITY_SUMMARY,
    BODY_COMPOSITION
}

/** The source used when the SDK is not built in or the capability is switched off. It never touches the SDK. */
class NoOpSamsungHealthSource(private val reason: SamsungHealthAvailability) : SamsungHealthSource {
    init {
        require(reason == SamsungHealthAvailability.NOT_BUILT || reason == SamsungHealthAvailability.DISABLED) {
            "A no-op source is either not built or disabled"
        }
    }

    override suspend fun availability(): SamsungHealthAvailability = reason

    override suspend fun grantedTypes(): Set<SamsungDataType> = emptySet()

    override suspend fun requestReadAccess(activity: Activity): Set<SamsungDataType> = emptySet()

    override suspend fun readPoints(type: SamsungDataType, start: Instant, end: Instant): List<SamsungPoint> = emptyList()

    override suspend fun readDailyTotals(type: SamsungDataType, days: ClosedRange<LocalDate>): Map<LocalDate, Double?> = emptyMap()
}
