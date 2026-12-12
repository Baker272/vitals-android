package dev.baker272.vitals.data.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SourceChanges
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.data.healthconnect.mapper.RecordMapper
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import kotlin.reflect.KClass

/**
 * Tier 1 [HealthSource] backed by Health Connect. Read-only: it never inserts, updates or deletes records.
 *
 * Every read first checks the granted permissions, so a metric whose access was revoked returns empty results instead of
 * throwing. Nothing here logs record content.
 *
 * @param sdkStatus returns a `HealthConnectClient.SDK_*` status; checked before any client call.
 * @param client creates the client; only called when the SDK is available.
 */
@Suppress("TooManyFunctions") // One override per HealthSource read plus small private helpers.
class HealthConnectSource(
    private val sdkStatus: () -> Int,
    private val client: () -> HealthConnectClient,
    private val mapper: RecordMapper
) : HealthSource {
    private val workoutAggregates = WorkoutAggregates(client)

    override suspend fun availability(): SourceAvailability = when (sdkStatus()) {
        HealthConnectClient.SDK_AVAILABLE -> SourceAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> SourceAvailability.UPDATE_REQUIRED
        else -> SourceAvailability.UNAVAILABLE
    }

    override suspend fun grantedMetrics(): Set<MetricId> {
        if (availability() != SourceAvailability.AVAILABLE) return emptySet()
        val granted = client().permissionController.getGrantedPermissions()
        return METRIC_RECORD_TYPES.keys.filterTo(mutableSetOf()) { readPermission(it) in granted }
    }

    override suspend fun readMeasurements(metric: MetricId, start: Instant, end: Instant): List<Measurement> {
        if (metric == MetricId.SLEEP_DURATION || metric !in grantedMetrics()) return emptyList()
        return readAll(METRIC_RECORD_TYPES.getValue(metric), TimeRangeFilter.between(start, end))
            .flatMap(mapper::measurements)
            .filter { it.metric == metric && !it.start.instant.isBefore(start) && it.start.instant.isBefore(end) }
            .sortedBy { it.start.instant }
    }

    /**
     * Uses `aggregateGroupByPeriod` over a local date-time range. Health Connect then places each record by its own offset,
     * so a travel day is split the way the owner lived it.
     */
    override suspend fun readDailyTotals(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, Double> {
        val total = requireNotNull(DAILY_TOTAL_METRICS[metric]) { "$metric has no daily total" }
        if (metric !in grantedMetrics()) return emptyMap()
        val groups =
            client().aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(total.aggregate),
                    timeRangeFilter = TimeRangeFilter.between(days.start.atStartOfDay(), days.endInclusive.plusDays(1).atStartOfDay()),
                    timeRangeSlicer = Period.ofDays(1)
                )
            )
        return groups
            .mapNotNull { group -> total.valueIn(group.result)?.let { group.startTime.toLocalDate() to it } }
            .toMap()
    }

    /** Uses Health Connect's min, max, average and count aggregates per local day, placed as in [readDailyTotals]. */
    override suspend fun readDailyRanges(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, DailyRange> {
        val range = requireNotNull(DAILY_RANGE_METRICS[metric]) { "$metric has no daily range" }
        if (metric !in grantedMetrics()) return emptyMap()
        val groups =
            client().aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = range.all,
                    timeRangeFilter = TimeRangeFilter.between(days.start.atStartOfDay(), days.endInclusive.plusDays(1).atStartOfDay()),
                    timeRangeSlicer = Period.ofDays(1)
                )
            )
        return groups
            .mapNotNull { group ->
                val result = group.result
                val min = result[range.min] ?: return@mapNotNull null
                val max = result[range.max] ?: return@mapNotNull null
                val average = result[range.average] ?: return@mapNotNull null
                val count = result[range.count]?.takeIf { it > 0 } ?: return@mapNotNull null
                group.startTime.toLocalDate() to DailyRange(min.toDouble(), max.toDouble(), average.toDouble(), count)
            }
            .toMap()
    }

    override suspend fun readSleepSessions(start: Instant, end: Instant): List<SleepSession> {
        if (MetricId.SLEEP_DURATION !in grantedMetrics()) return emptyList()
        // Sessions that end in the window can start before it; widen the read and filter on the end.
        return readAll(SleepSessionRecord::class, TimeRangeFilter.between(start.minus(SLEEP_LOOKBACK), end))
            .filterIsInstance<SleepSessionRecord>()
            .map(mapper::sleepSession)
            .filter { !it.end.instant.isBefore(start) && it.end.instant.isBefore(end) }
            .sortedBy { it.start.instant }
    }

    override suspend fun readWorkouts(start: Instant, end: Instant): List<WorkoutSession> {
        if (!workoutsGranted()) return emptyList()
        val sessions =
            readAll(ExerciseSessionRecord::class, TimeRangeFilter.between(start, end))
                .filterIsInstance<ExerciseSessionRecord>()
                .map(mapper::workout)
                .filter { !it.start.instant.isBefore(start) && it.start.instant.isBefore(end) }
                .sortedBy { it.start.instant }
        return workoutAggregates.fill(sessions, grantedMetrics())
    }

    override suspend fun changesToken(metrics: Set<MetricId>): String {
        val types = (metrics intersect grantedMetrics()).mapTo(mutableSetOf()) { METRIC_RECORD_TYPES.getValue(it) }
        if (workoutsGranted()) types += ExerciseSessionRecord::class
        require(types.isNotEmpty()) { "No granted record types to follow" }
        return client().getChangesToken(ChangesTokenRequest(recordTypes = types))
    }

    override suspend fun changes(token: String): SourceChanges {
        val response = client().getChanges(token)
        if (response.changesTokenExpired) return SourceChanges.TokenExpired
        val upserted = response.changes.filterIsInstance<UpsertionChange>().map { it.record }
        val workouts = upserted.filterIsInstance<ExerciseSessionRecord>().map(mapper::workout)
        return SourceChanges.Batch(
            measurements = upserted.flatMap(mapper::measurements),
            sleepSessions = upserted.filterIsInstance<SleepSessionRecord>().map(mapper::sleepSession),
            workouts = if (workouts.isEmpty()) workouts else workoutAggregates.fill(workouts, grantedMetrics()),
            deletedSourceIds = response.changes.filterIsInstance<DeletionChange>().map { it.recordId },
            nextToken = response.nextChangesToken,
            hasMore = response.hasMore
        )
    }

    override suspend fun workoutsGranted(): Boolean = availability() == SourceAvailability.AVAILABLE &&
        WORKOUT_PERMISSION in client().permissionController.getGrantedPermissions()

    private suspend fun readAll(type: KClass<out Record>, filter: TimeRangeFilter): List<Record> {
        val records = mutableListOf<Record>()
        var pageToken: String? = null
        do {
            val response = client().readRecords(ReadRecordsRequest(type, filter, pageSize = PAGE_SIZE, pageToken = pageToken))
            records += response.records
            pageToken = response.pageToken
        } while (pageToken != null)
        return records
    }

    private companion object {
        const val PAGE_SIZE = 1000
        val SLEEP_LOOKBACK: java.time.Duration = java.time.Duration.ofHours(36)
    }
}
