package dev.baker272.vitals.data.repository.sync

import androidx.room.withTransaction
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.entity.DailyHeartRateHistogramEntity
import dev.baker272.vitals.core.database.entity.DailyRangeEntity
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.database.entity.SyncStateEntity
import dev.baker272.vitals.core.database.entity.WorkoutHeartRateSampleEntity
import dev.baker272.vitals.core.database.rowId
import dev.baker272.vitals.core.database.toEntities
import dev.baker272.vitals.core.database.toEntity
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SourceChanges
import dev.baker272.vitals.core.model.SyncFailure
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** Outcome of one [HealthSyncer.sync] call. Carries counts only, never values. */
sealed interface SyncOutcome {
    /** The cache now matches the source. [full] is true when a bounded time-range resync ran. */
    data class Success(val full: Boolean, val changedRecords: Int) : SyncOutcome

    /** Nothing was written past the last committed batch. Cached data stays as it was. */
    data class Failure(val reason: SyncFailure) : SyncOutcome
}

/** What the source lets the app read right now. */
internal data class Access(val metrics: Set<MetricId>, val workouts: Boolean) {
    val isEmpty: Boolean get() = metrics.isEmpty() && !workouts

    /** Stable text form of what a changes token follows, stored as `sync_state.token_scope`. */
    val scope: String get() = (
        metrics.map {
            it.key
        } + listOfNotNull(HealthSyncer.WORKOUTS_SCOPE.takeIf { workouts })
        ).sorted().joinToString(",")
}

/** A source-side daily rollup, read before the write transaction so no source call happens inside it. */
private sealed interface Rollup {
    val metric: MetricId
    val days: ClosedRange<LocalDate>

    data class Totals(override val metric: MetricId, override val days: ClosedRange<LocalDate>, val byDay: Map<LocalDate, Double>) : Rollup

    data class Ranges(override val metric: MetricId, override val days: ClosedRange<LocalDate>, val byDay: Map<LocalDate, DailyRange>) :
        Rollup
}

/** Heart rate detail read before the write transaction: buckets for [days] and the bins of [workoutIds]. */
private class HeartRateRollup(
    val days: ClosedRange<LocalDate>,
    val buckets: List<DailyHeartRateHistogramEntity>,
    val workoutIds: List<String>,
    val bins: List<WorkoutHeartRateSampleEntity>
)

/**
 * Copies one [HealthSource] into the Room cache.
 *
 * - First sync, and whenever the changes token cannot be used: a bounded time-range read of the last [window], replacing the
 *   cached rows in that window.
 * - Later syncs: the source's change feed, applied batch by batch, each in one transaction with its new token, so a sync that
 *   stops halfway resumes from the last committed batch.
 * - The token follows only the metrics granted when it was issued. If the granted set changes, the next sync is a full resync,
 *   so a newly granted metric is read in full and a revoked one stops updating. Rows of a revoked metric stay in the cache and
 *   the UI marks the metric as missing permission.
 * - SUM metrics (steps, distance, calories) cache their readings plus the source's deduplicated daily totals.
 * - RANGE metrics (heart rate) cache no raw samples: only the source's daily range and the single latest reading, so the
 *   table stays bounded. Heart rate also gets seconds per 5 bpm bucket per day and 10 second bins inside workouts (schema 3),
 *   computed here from the source's series, which is then dropped.
 * - A full resync also runs every [fullResyncInterval], or straight away if the clock moved back past the last one. It
 *   refreshes rollups for days the change feed cannot reach, such as a deleted heart rate sample on an earlier day.
 *
 * Never logs or returns values.
 */
@Suppress("TooManyFunctions") // Small private steps of one sync algorithm, kept together for readability.
class HealthSyncer(
    private val source: HealthSource,
    private val database: VitalsDatabase,
    private val clock: Clock,
    private val sourceKey: String = HEALTH_CONNECT,
    private val window: Duration = DEFAULT_WINDOW,
    private val fullResyncInterval: Duration = DEFAULT_FULL_RESYNC_INTERVAL
) {
    private val measurements = database.measurementDao()
    private val totals = database.dailyTotalDao()
    private val ranges = database.dailyRangeDao()
    private val sleep = database.sleepDao()
    private val workouts = database.workoutDao()
    private val workoutHeartRate = database.workoutHeartRateDao()
    private val heartRateHistogram = database.heartRateHistogramDao()
    private val state = database.syncStateDao()

    /** Runs one sync. Safe to call again after any outcome. */
    @Suppress("TooGenericExceptionCaught") // Any source failure becomes a calm SyncFailure; cancellation is rethrown.
    suspend fun sync(): SyncOutcome = try {
        when (source.availability()) {
            SourceAvailability.AVAILABLE -> syncAvailable()
            SourceAvailability.UPDATE_REQUIRED, SourceAvailability.UNAVAILABLE -> SyncOutcome.Failure(SyncFailure.SOURCE_UNAVAILABLE)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: SecurityException) {
        SyncOutcome.Failure(SyncFailure.PERMISSION_REVOKED)
    } catch (_: Exception) {
        SyncOutcome.Failure(SyncFailure.UNKNOWN)
    }

    private suspend fun syncAvailable(): SyncOutcome {
        val access = Access(source.grantedMetrics(), source.workoutsGranted())
        val previous = state.get(sourceKey)
        val now = clock.instant()
        val token = previous?.changesToken
        val fullDue = previous?.lastFullSyncEpochMs?.let { fullResyncDue(Instant.ofEpochMilli(it), now) } ?: true
        return when {
            access.isEmpty -> revokeAll(previous)
            token == null || previous.tokenScope != access.scope || fullDue -> fullResync(access, now)
            else -> incremental(access, token, previous)
        }
    }

    /** Nothing is readable: drop every cached row of this source and the token, keeping only "last updated". */
    private suspend fun revokeAll(previous: SyncStateEntity?): SyncOutcome {
        database.withTransaction {
            purgeRevoked(Access(emptySet(), workouts = false))
            if (previous != null) state.upsert(previous.copy(changesToken = null, tokenScope = null, lastFullSyncEpochMs = null))
        }
        return SyncOutcome.Failure(SyncFailure.PERMISSION_REVOKED)
    }

    /**
     * Revoking access reads as "stop having this": the next sync that sees it removes every cached row of that type. The data
     * stays in the source, so granting access again simply reads it again.
     */
    private suspend fun purgeRevoked(access: Access) {
        for (metric in MetricId.entries - access.metrics) {
            measurements.deleteMetric(sourceKey, metric.key)
            totals.deleteMetric(sourceKey, metric.key)
            ranges.deleteMetric(sourceKey, metric.key)
        }
        if (MetricId.SLEEP_DURATION !in access.metrics) sleep.deleteAll(sourceKey)
        if (MetricId.HEART_RATE !in access.metrics) {
            workoutHeartRate.deleteAll(sourceKey)
            heartRateHistogram.deleteAll(sourceKey)
        }
        if (!access.workouts) workouts.deleteAll(sourceKey)
    }

    /** Due after [fullResyncInterval], or straight away if the clock moved back past the last full resync. */
    private fun fullResyncDue(last: Instant, now: Instant): Boolean = now.isBefore(last) || !now.isBefore(last.plus(fullResyncInterval))

    private suspend fun fullResync(access: Access, now: Instant): SyncOutcome {
        val granted = access.metrics
        // Take the token first, so changes made while the window is read arrive with the next incremental sync.
        val token = source.changesToken(granted)
        val start = now.minus(window)
        val rawMetrics = granted.filter { it != MetricId.SLEEP_DURATION && !isRange(it) }
        val readings = rawMetrics.associateWith { source.readMeasurements(it, start, now) }
        val latest = granted.filter(::isRange).associateWith { source.readMeasurements(it, now.minus(LATEST_LOOKBACK), now).latest() }
        val sessions = source.readSleepSessions(start, now)
        val sessionsWorkouts = source.readWorkouts(start, now)
        // The first local day of the window is only partly readable, so its rollup would be too low. Start the day after.
        val days = localDay(start).plusDays(1)..localDay(now)
        val rollups = readRollups(granted.filter(::isRolledUp).associateWith { days })
        val heartRate = readHeartRateDetail(granted, days, sessionsWorkouts.map { it.span() }, start)

        database.withTransaction {
            purgeRevoked(access)
            readings.forEach { (metric, rows) ->
                measurements.deleteRange(sourceKey, metric.key, start.toEpochMilli(), now.toEpochMilli())
                measurements.upsert(rows.map { it.toEntity(sourceKey) })
            }
            latest.forEach { (metric, reading) -> if (reading != null) replaceLatest(metric, reading) }
            sleep.deleteRange(sourceKey, start.toEpochMilli(), now.toEpochMilli())
            writeSleep(sessions)
            workouts.deleteRange(sourceKey, start.toEpochMilli(), now.toEpochMilli())
            workouts.upsert(sessionsWorkouts.map { it.toEntity(sourceKey) })
            writeRollups(rollups, now)
            writeHeartRateDetail(heartRate)
            state.upsert(SyncStateEntity(sourceKey, token, now.toEpochMilli(), access.scope, now.toEpochMilli()))
        }
        val count = readings.values.sumOf { it.size } + latest.values.count { it != null } + sessions.size + sessionsWorkouts.size
        return SyncOutcome.Success(full = true, changedRecords = count)
    }

    private suspend fun incremental(access: Access, startToken: String, previous: SyncStateEntity): SyncOutcome {
        var token = startToken
        var changed = 0
        while (true) {
            val batch =
                when (val changes = source.changes(token)) {
                    SourceChanges.TokenExpired -> return fullResync(access, clock.instant())
                    is SourceChanges.Batch -> changes
                }
            applyBatch(batch, access.metrics, previous)
            changed += batch.measurements.size + batch.sleepSessions.size + batch.workouts.size + batch.deletedSourceIds.size
            token = batch.nextToken
            if (!batch.hasMore) break
        }
        return SyncOutcome.Success(full = false, changedRecords = changed)
    }

    private suspend fun applyBatch(batch: SourceChanges.Batch, granted: Set<MetricId>, previous: SyncStateEntity) {
        val now = clock.instant()
        val (rangeReadings, rawReadings) = batch.measurements.partition { isRange(it.metric) }
        val affected = mutableMapOf<MetricId, MutableSet<LocalDate>>()
        batch.measurements.filter {
            isRolledUp(it.metric)
        }.forEach { affected.getOrPut(it.metric) { mutableSetOf() } += it.start.localDate }
        // Today's rollup moves with every new reading, and is cheap to refresh.
        granted.filter(::isRolledUp).forEach { affected.getOrPut(it) { mutableSetOf() } += localDay(now) }
        for (id in batch.deletedSourceIds) {
            measurements.daysOfRecord(sourceKey, id).forEach { row ->
                MetricId.fromKey(row.metric)?.takeIf(::isRolledUp)?.let {
                    affected.getOrPut(it) { mutableSetOf() } += LocalDate.ofEpochDay(row.localEpochDay)
                }
            }
        }
        val rollups = readRollups(affected.filterKeys { it in granted }.mapValues { (_, days) -> days.min()..days.max() })
        val heartRate =
            affected[MetricId.HEART_RATE]?.let { days ->
                val range = days.min()..days.max()
                val deleted = batch.deletedSourceIds.toSet()
                // Cached workouts that start from the day before the range may overlap it; re-cut their bins too.
                val cached =
                    workouts.startingIn(sourceKey, dayStart(range.start.minusDays(1)).toEpochMilli(), now.toEpochMilli())
                        .filter { it.sourceId !in deleted }
                        .map { WorkoutSpan(it.id, Instant.ofEpochMilli(it.time.startEpochMs), Instant.ofEpochMilli(it.time.endEpochMs)) }
                val fromBatch = batch.workouts.filter { it.sourceId !in deleted }.map { it.span() }
                readHeartRateDetail(granted, range, (cached + fromBatch).distinctBy { it.id }, dayStart(range.start))
            }

        database.withTransaction {
            for (id in batch.deletedSourceIds) {
                measurements.deleteRecord(sourceKey, id)
                sleep.deleteBySourceIds(sourceKey, listOf(id))
                workouts.deleteBySourceIds(sourceKey, listOf(id))
            }
            writeMeasurements(rawReadings)
            rangeReadings.groupBy { it.metric }.forEach { (metric, rows) -> keepLatest(metric, rows.latest()!!) }
            writeSleep(batch.sleepSessions)
            workouts.upsert(batch.workouts.map { it.toEntity(sourceKey) })
            writeRollups(rollups, now)
            writeHeartRateDetail(heartRate)
            state.upsert(previous.copy(changesToken = batch.nextToken, lastSuccessEpochMs = now.toEpochMilli()))
        }
    }

    /** An updated series record replaces all of its rows, so a series that lost samples leaves none behind. */
    private suspend fun writeMeasurements(rows: List<Measurement>) {
        rows.map { it.sourceId.substringBefore(SERIES_SEPARATOR) }.distinct().forEach { measurements.deleteRecord(sourceKey, it) }
        measurements.upsert(rows.map { it.toEntity(sourceKey) })
    }

    /** RANGE metrics keep one cached reading, the most recent, beside their daily ranges. */
    private suspend fun replaceLatest(metric: MetricId, reading: Measurement) {
        measurements.deleteMetric(sourceKey, metric.key)
        measurements.upsert(listOf(reading.toEntity(sourceKey)))
    }

    private suspend fun keepLatest(metric: MetricId, candidate: Measurement) {
        val current = measurements.latest(sourceKey, metric.key)
        if (current == null || candidate.start.instant.toEpochMilli() >= current.time.startEpochMs) replaceLatest(metric, candidate)
    }

    /** Daily totals for SUM metrics and daily ranges for RANGE metrics, read from the source before the write transaction. */
    private suspend fun readRollups(days: Map<MetricId, ClosedRange<LocalDate>>): List<Rollup> = days.map { (metric, range) ->
        if (isSum(metric)) {
            Rollup.Totals(metric, range, source.readDailyTotals(metric, range))
        } else {
            Rollup.Ranges(metric, range, source.readDailyRanges(metric, range))
        }
    }

    private suspend fun writeRollups(rollups: List<Rollup>, now: Instant) {
        val stamp = now.toEpochMilli()
        for (rollup in rollups) {
            val from = rollup.days.start.toEpochDay()
            val to = rollup.days.endInclusive.toEpochDay()
            when (rollup) {
                is Rollup.Totals -> {
                    totals.deleteRange(sourceKey, rollup.metric.key, from, to)
                    totals.upsert(
                        rollup.byDay.map { (day, value) ->
                            DailyTotalEntity(sourceKey, rollup.metric.key, day.toEpochDay(), value, stamp)
                        }
                    )
                }

                is Rollup.Ranges -> {
                    ranges.deleteRange(sourceKey, rollup.metric.key, from, to)
                    ranges.upsert(
                        rollup.byDay.map { (day, r) ->
                            DailyRangeEntity(sourceKey, rollup.metric.key, day.toEpochDay(), r.min, r.max, r.average, r.sampleCount, stamp)
                        }
                    )
                }
            }
        }
    }

    /**
     * Reads the heart rate series once, from [readFrom] or the earliest workout start, and cuts it into day buckets for [days]
     * and bins for [spans]. Null when heart rate is not granted.
     */
    private suspend fun readHeartRateDetail(
        granted: Set<MetricId>,
        days: ClosedRange<LocalDate>,
        spans: List<WorkoutSpan>,
        readFrom: Instant
    ): HeartRateRollup? {
        if (MetricId.HEART_RATE !in granted) return null
        val from = (spans.map { it.start } + readFrom).min()
        val samples = source.readMeasurements(MetricId.HEART_RATE, from, clock.instant())
        return HeartRateRollup(
            days = days,
            buckets = HeartRateDetail.dailyHistogram(sourceKey, samples, days),
            workoutIds = spans.map { it.id },
            bins = HeartRateDetail.workoutBins(spans, samples)
        )
    }

    /** Must run after the workouts it covers are written, since bins reference them. */
    private suspend fun writeHeartRateDetail(rollup: HeartRateRollup?) {
        if (rollup == null) return
        heartRateHistogram.replace(sourceKey, rollup.days.start.toEpochDay(), rollup.days.endInclusive.toEpochDay(), rollup.buckets)
        workoutHeartRate.replace(rollup.workoutIds, rollup.bins)
    }

    private fun WorkoutSession.span() = WorkoutSpan(rowId(sourceKey, sourceId), start.instant, end.instant)

    private fun dayStart(day: LocalDate): Instant = day.atStartOfDay(clock.zone).toInstant()

    private suspend fun writeSleep(sessions: List<SleepSession>) {
        if (sessions.isEmpty()) return
        val entities = sessions.map { it.toEntities(sourceKey) }
        sleep.replace(entities.map { it.first }, entities.flatMap { it.second })
    }

    private fun localDay(instant: Instant): LocalDate = instant.atZone(clock.zone).toLocalDate()

    /** Defaults and keys. */
    companion object {
        /** Cache key of the Health Connect source. */
        const val HEALTH_CONNECT = "health_connect"

        /** Health Connect's default read window before history access is granted. */
        val DEFAULT_WINDOW: Duration = Duration.ofDays(30)

        /** How often a full resync refreshes the whole window. */
        val DEFAULT_FULL_RESYNC_INTERVAL: Duration = Duration.ofDays(1)

        private const val SERIES_SEPARATOR = '#'

        /** How far back a full resync looks for the latest reading of a RANGE metric. */
        private val LATEST_LOOKBACK: Duration = Duration.ofDays(1)

        private fun isSum(metric: MetricId) = MetricCatalog[metric].aggregation == AggregationKind.SUM

        private fun isRange(metric: MetricId) = MetricCatalog[metric].aggregation == AggregationKind.RANGE

        /** Metrics whose daily value comes from a source-side rollup rather than cached readings. */
        private fun isRolledUp(metric: MetricId) = isSum(metric) || isRange(metric)

        private fun List<Measurement>.latest(): Measurement? = maxByOrNull { it.start.instant }

        /** Scope entry for workouts, which are not a metric. */
        internal const val WORKOUTS_SCOPE = "workouts"
    }
}
