package dev.baker272.vitals.core.testing

import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SourceChanges
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.Instant
import java.time.LocalDate

/**
 * Scripted [dev.baker272.vitals.core.model.HealthSource] backed by a [SyntheticDataset].
 *
 * Tests change [availability], [granted] and the dataset between calls to script permission revocation, token expiry and new
 * data. Reads of a metric that is not granted return empty results, as the real source does.
 */
@Suppress("TooManyFunctions") // Implements HealthSource plus scripting hooks.
class FakeHealthSource(
    dataset: SyntheticDataset = SyntheticDatasets.normal(),
    var availability: SourceAvailability = SourceAvailability.AVAILABLE,
    var granted: Set<MetricId> = MetricId.entries.toSet(),
    /** Whether workouts are readable; scripted separately because workouts are not a metric. */
    var workoutAccess: Boolean = true
) : dev.baker272.vitals.core.model.HealthSource {
    /** The records currently held. Replace it to simulate a sync from the watch. */
    var dataset: SyntheticDataset = dataset
        private set

    private val changeLog = mutableListOf<SourceChanges.Batch>()
    private var tokensExpired = false

    /** Number of read calls, for tests that assert incremental sync avoids full reads. */
    var readCount: Int = 0
        private set

    override suspend fun availability(): SourceAvailability = availability

    override suspend fun grantedMetrics(): Set<MetricId> = granted

    override suspend fun workoutsGranted(): Boolean = workoutAccess

    override suspend fun readMeasurements(metric: MetricId, start: Instant, end: Instant): List<Measurement> {
        readCount++
        if (metric !in granted) return emptyList()
        return dataset.measurements.filter { it.metric == metric && !it.start.instant.isBefore(start) && it.start.instant.isBefore(end) }
    }

    /**
     * Sums each origin's readings per local day and keeps the largest origin total, a simple stand-in for Health Connect's
     * priority-based deduplication. Days are taken from each record's own offset, as Health Connect does.
     */
    override suspend fun readDailyTotals(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, Double> {
        readCount++
        require(MetricCatalog[metric].aggregation == AggregationKind.SUM) { "readDailyTotals is for SUM metrics only" }
        if (metric !in granted) return emptyMap()
        return dataset.measurements
            .filter { it.metric == metric && it.start.localDate in days }
            .groupBy { it.start.localDate }
            .mapValues { (_, readings) -> readings.groupBy { it.origin.packageName }.values.maxOf { r -> r.sumOf { it.value } } }
    }

    /** Min, max, mean and count of each local day's readings, across every origin. */
    override suspend fun readDailyRanges(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, DailyRange> {
        readCount++
        require(MetricCatalog[metric].aggregation == AggregationKind.RANGE) { "readDailyRanges is for RANGE metrics only" }
        if (metric !in granted) return emptyMap()
        return dataset.measurements
            .filter { it.metric == metric && it.start.localDate in days }
            .groupBy { it.start.localDate }
            .mapValues { (_, readings) ->
                val values = readings.map { it.value }
                DailyRange(values.min(), values.max(), values.average(), values.size.toLong())
            }
    }

    override suspend fun readSleepSessions(start: Instant, end: Instant): List<SleepSession> {
        readCount++
        if (MetricId.SLEEP_DURATION !in granted) return emptyList()
        return dataset.sleepSessions.filter { !it.end.instant.isBefore(start) && it.end.instant.isBefore(end) }
    }

    override suspend fun readWorkouts(start: Instant, end: Instant): List<WorkoutSession> {
        readCount++
        if (!workoutAccess) return emptyList()
        return dataset.workouts.filter { !it.start.instant.isBefore(start) && it.start.instant.isBefore(end) }
    }

    override suspend fun changesToken(metrics: Set<MetricId>): String {
        tokensExpired = false
        return token(changeLog.size)
    }

    override suspend fun changes(token: String): SourceChanges {
        val position = token.removePrefix(TOKEN_PREFIX).toIntOrNull()
        return when {
            tokensExpired || position == null || position > changeLog.size -> SourceChanges.TokenExpired
            position == changeLog.size -> SourceChanges.Batch(emptyList(), emptyList(), emptyList(), emptyList(), token, hasMore = false)
            else -> changeLog[position].copy(nextToken = token(position + 1), hasMore = position + 1 < changeLog.size)
        }
    }

    /** Adds records, as if the watch synced, and appends them to the change feed. */
    fun addRecords(
        measurements: List<Measurement> = emptyList(),
        sleepSessions: List<SleepSession> = emptyList(),
        workouts: List<WorkoutSession> = emptyList()
    ) {
        dataset =
            dataset.copy(
                measurements = dataset.measurements + measurements,
                sleepSessions = dataset.sleepSessions + sleepSessions,
                workouts = dataset.workouts + workouts
            )
        changeLog += SourceChanges.Batch(measurements, sleepSessions, workouts, emptyList(), "", hasMore = false)
    }

    /** Deletes records by source id and appends the deletion to the change feed. */
    fun deleteRecords(sourceIds: Set<String>) {
        dataset =
            dataset.copy(
                measurements = dataset.measurements.filterNot { it.sourceId in sourceIds },
                sleepSessions = dataset.sleepSessions.filterNot { it.sourceId in sourceIds },
                workouts = dataset.workouts.filterNot { it.sourceId in sourceIds }
            )
        changeLog += SourceChanges.Batch(emptyList(), emptyList(), emptyList(), sourceIds.toList(), "", hasMore = false)
    }

    /** Makes every issued token expired until the next [changesToken] call. */
    fun expireTokens() {
        tokensExpired = true
    }

    private companion object {
        const val TOKEN_PREFIX = "fake-token-"

        fun token(position: Int) = "$TOKEN_PREFIX$position"
    }
}
