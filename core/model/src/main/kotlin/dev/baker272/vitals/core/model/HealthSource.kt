package dev.baker272.vitals.core.model

import java.time.Instant
import java.time.LocalDate

/** Whether a data source can be used on this phone. */
enum class SourceAvailability {
    AVAILABLE,

    /** The source exists but must be updated before it can be used. The UI shows a real screen for this. */
    UPDATE_REQUIRED,
    UNAVAILABLE
}

/** A batch from a source's change feed, or the signal that the token is no longer valid. */
sealed interface SourceChanges {
    /**
     * Changes since the previous token.
     *
     * @property deletedSourceIds source ids of records deleted at the source; the cache removes them.
     * @property hasMore true if another call with [nextToken] returns more changes straight away.
     */
    data class Batch(
        val measurements: List<Measurement>,
        val sleepSessions: List<SleepSession>,
        val workouts: List<WorkoutSession>,
        val deletedSourceIds: List<String>,
        val nextToken: String,
        val hasMore: Boolean
    ) : SourceChanges

    /** The token expired or was never valid. The caller falls back to a bounded time-range resync. */
    data object TokenExpired : SourceChanges
}

/**
 * Read-only access to one source of health records, such as Health Connect (Tier 1).
 *
 * Implementations never write to the source and never log values. Every read returns only metrics whose read access is
 * granted; a metric without access returns empty results rather than failing, so a revoked permission degrades quietly.
 */
interface HealthSource {
    /** Whether the source can be used right now. Checked on every launch. */
    suspend fun availability(): SourceAvailability

    /** Metrics whose read access is currently granted. */
    suspend fun grantedMetrics(): Set<MetricId>

    /** Whether workouts can be read. Workouts are not a metric but have their own read access. */
    suspend fun workoutsGranted(): Boolean

    /** Raw readings of [metric] with a start in `[start, end)`, oldest first. */
    suspend fun readMeasurements(metric: MetricId, start: Instant, end: Instant): List<Measurement>

    /**
     * Daily totals of a [AggregationKind.SUM] metric for each local day in [days], using the source's own deduplication
     * across writing apps. Each record counts toward the local day at its own offset, so a travel day splits the way the owner
     * lived it. Days with no data are absent from the map, never zero.
     */
    suspend fun readDailyTotals(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, Double>

    /**
     * Daily range of a [AggregationKind.RANGE] metric, such as heart rate, for each local day in [days], computed by the source
     * so raw samples never need to be cached. Days are placed as in [readDailyTotals]. Days with no data are absent.
     */
    suspend fun readDailyRanges(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, DailyRange>

    /** Sleep sessions that end in `[start, end)`, oldest first. */
    suspend fun readSleepSessions(start: Instant, end: Instant): List<SleepSession>

    /** Workouts that start in `[start, end)`, oldest first. */
    suspend fun readWorkouts(start: Instant, end: Instant): List<WorkoutSession>

    /** A token for [changes] that covers [metrics] from now on. */
    suspend fun changesToken(metrics: Set<MetricId>): String

    /** Changes since [token]. */
    suspend fun changes(token: String): SourceChanges
}

/** One local day's range of a [AggregationKind.RANGE] metric, in internal units. */
data class DailyRange(val min: Double, val max: Double, val average: Double, val sampleCount: Long) {
    init {
        require(min <= average && average <= max) { "average must lie within [min, max]" }
        require(sampleCount > 0) { "a range needs at least one sample" }
    }
}

/** State of the background sync, shown as "last updated" so a failed sync never blanks a screen. */
sealed interface SyncStatus {
    /** Time of the last successful sync, or null if none has completed yet. */
    val lastSuccess: Instant?

    /** No sync is running. */
    data class Idle(override val lastSuccess: Instant?) : SyncStatus

    /** A sync is running. Cached data stays on screen. */
    data class Running(override val lastSuccess: Instant?) : SyncStatus

    /** The last sync failed. Cached data stays on screen with [lastSuccess]. */
    data class Failed(override val lastSuccess: Instant?, val reason: SyncFailure) : SyncStatus
}

/** Why a sync failed, in categories the UI can word calmly. Never carries record content. */
enum class SyncFailure {
    SOURCE_UNAVAILABLE,
    PERMISSION_REVOKED,
    RATE_LIMITED,
    UNKNOWN
}
