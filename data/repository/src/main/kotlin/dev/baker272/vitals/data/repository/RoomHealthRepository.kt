package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.dao.MetricOrigin
import dev.baker272.vitals.core.database.entity.DailyRangeEntity
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.database.entity.OriginColumns
import dev.baker272.vitals.core.database.toModel
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DiagnosticsSubject
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.RunState
import dev.baker272.vitals.data.repository.sync.SyncRunner
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Asks for a sync to run soon. Implemented with WorkManager in the app and directly in tests. */
fun interface SyncScheduler {
    /** Queues one sync. Returns once queued. */
    suspend fun schedule()
}

/**
 * [HealthRepository] backed by the Room cache that [HealthSyncer] fills. Every Flow reads only from Room, so cached data
 * stays on screen whatever the sync does.
 *
 * Several sources may hold a daily total or range for the same day. Today only Health Connect writes them; when a second
 * source arrives, [preferredSources] decides which one a screen shows.
 */
class RoomHealthRepository(
    private val database: VitalsDatabase,
    private val runner: SyncRunner,
    private val scheduler: SyncScheduler,
    private val preferredSources: List<String> = listOf(HealthSyncer.HEALTH_CONNECT),
    private val clock: Clock = Clock.systemDefaultZone(),
    private val diagnosticMetrics: List<MetricId> = V01_DIAGNOSTIC_METRICS
) : HealthRepository {
    override fun observeDailySeries(metric: MetricId, days: ClosedRange<LocalDate>): Flow<DailySeries> {
        val from = days.start.toEpochDay()
        val to = days.endInclusive.toEpochDay()
        return when {
            metric == MetricId.SLEEP_DURATION -> observeSleepSessions(days).map { DailySeriesBuilder.buildSleep(days, it) }

            aggregation(metric) == AggregationKind.SUM ->
                combine(observeMeasurements(metric, days), database.dailyTotalDao().observe(metric.key, from, to)) { readings, totals ->
                    DailySeriesBuilder.build(metric, days, readings, totals = preferred(totals) { it.source }.associate(::totalOf))
                }

            aggregation(metric) == AggregationKind.RANGE ->
                database.dailyRangeDao().observe(metric.key, from, to).map { rows ->
                    DailySeriesBuilder.buildFromRanges(metric, days, preferred(rows) { it.source }.associate(::rangeOf))
                }

            else -> observeMeasurements(metric, days).map { DailySeriesBuilder.build(metric, days, it) }
        }.distinctUntilChanged()
    }

    /** For RANGE metrics such as heart rate, only the latest reading is cached; use [observeDailySeries] for the days. */
    override fun observeMeasurements(metric: MetricId, days: ClosedRange<LocalDate>): Flow<List<Measurement>> = database
        .measurementDao()
        .observe(metric.key, days.start.toEpochDay(), days.endInclusive.toEpochDay())
        .map { rows -> rows.mapNotNull { it.toModel() } }

    override fun observeSleepSessions(days: ClosedRange<LocalDate>): Flow<List<SleepSession>> = database
        .sleepDao()
        .observe(days.start.toEpochDay(), days.endInclusive.toEpochDay())
        .map { rows -> rows.map { it.toModel() } }

    override fun observeWorkouts(days: ClosedRange<LocalDate>): Flow<List<WorkoutSession>> = database
        .workoutDao()
        .observe(days.start.toEpochDay(), days.endInclusive.toEpochDay())
        .map { rows -> rows.map { it.toModel() } }

    override fun observeAvailability(): Flow<Map<MetricId, MetricAvailability>> {
        val withData =
            combine(
                database.measurementDao().observeMetricsWithData(),
                database.dailyTotalDao().observeMetricsWithData(),
                database.dailyRangeDao().observeMetricsWithData(),
                database.sleepDao().observeHasData()
            ) { readings, totals, ranges, hasSleep ->
                val keys = (readings + totals + ranges).mapNotNullTo(mutableSetOf()) { MetricId.fromKey(it) }
                if (hasSleep) keys + MetricId.SLEEP_DURATION else keys
            }
        return combine(withData, runner.availability, runner.granted) { present, availability, granted ->
            MetricId.entries.associateWith { metric ->
                when {
                    availability != null && availability != SourceAvailability.AVAILABLE && metric !in present ->
                        MetricAvailability.UNSUPPORTED

                    granted != null && metric !in granted -> MetricAvailability.PERMISSION_MISSING

                    metric in present -> MetricAvailability.AVAILABLE

                    else -> MetricAvailability.NO_DATA
                }
            }
        }.distinctUntilChanged()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeDiagnostics(): Flow<List<RecordDiagnostics>> = localDates(clock).flatMapLatest { today ->
        diagnosticsFrom(today.toEpochDay() - (RecordDiagnostics.DIAGNOSTICS_WINDOW_DAYS - 1))
    }

    private fun diagnosticsFrom(fromDay: Long): Flow<List<RecordDiagnostics>> {
        val dao = database.diagnosticsDao()
        val metrics =
            combine(dao.observeDaysWithData(fromDay), dao.observeNewest(), dao.observeOrigins()) { days, newest, origins ->
                Triple(days.associate { it.metric to it.days }, newest.associate { it.metric to it.newestEpochMs }, origins)
            }
        val sleep = combine(dao.observeSleepDays(fromDay), dao.observeSleepNewest(), dao.observeSleepOrigins(), ::Triple)
        val workouts = combine(dao.observeWorkoutDays(fromDay), dao.observeWorkoutNewest(), dao.observeWorkoutOrigins(), ::Triple)
        return combine(observeAvailability(), metrics, sleep, workouts) { availability, (days, newest, origins), sleepRows, workoutRows ->
            val metricRows =
                diagnosticMetrics.map { metric ->
                    val key = metric.key
                    if (metric == MetricId.SLEEP_DURATION) {
                        diagnostics(
                            DiagnosticsSubject.Metric(metric),
                            availability[metric],
                            sleepRows.first,
                            sleepRows.second,
                            sleepRows.third
                        )
                    } else {
                        diagnostics(
                            DiagnosticsSubject.Metric(metric),
                            availability[metric],
                            days[key] ?: 0,
                            newest[key],
                            origins.filter { it.metric == key }.map(MetricOrigin::origin)
                        )
                    }
                }
            // Workout read access is not tracked by the sync runner yet, so only data presence is known.
            val exerciseAvailability = if (workoutRows.first > 0 ||
                workoutRows.second != null
            ) {
                MetricAvailability.AVAILABLE
            } else {
                MetricAvailability.NO_DATA
            }
            metricRows +
                diagnostics(DiagnosticsSubject.Exercise, exerciseAvailability, workoutRows.first, workoutRows.second, workoutRows.third)
        }.distinctUntilChanged()
    }

    private fun diagnostics(
        subject: DiagnosticsSubject,
        availability: MetricAvailability?,
        days: Int,
        newestEpochMs: Long?,
        origins: List<OriginColumns>
    ) = RecordDiagnostics(
        subject = subject,
        availability = availability ?: MetricAvailability.NO_DATA,
        daysWithData30d = days.coerceIn(0, RecordDiagnostics.DIAGNOSTICS_WINDOW_DAYS),
        newestRecord = newestEpochMs?.let(Instant::ofEpochMilli),
        origins = origins.map(OriginColumns::toModel).distinct()
    )

    override val syncStatus: Flow<SyncStatus> =
        combine(runner.state, database.syncStateDao().observe(HealthSyncer.HEALTH_CONNECT)) { state, row ->
            val lastSuccess = row?.lastSuccessEpochMs?.let(Instant::ofEpochMilli)
            when (state) {
                RunState.Idle -> SyncStatus.Idle(lastSuccess)
                RunState.Running -> SyncStatus.Running(lastSuccess)
                is RunState.Failed -> SyncStatus.Failed(lastSuccess, state.reason)
            }
        }.distinctUntilChanged()

    override suspend fun requestSync() = scheduler.schedule()

    /** Keeps the rows of the most preferred source that has any; unknown sources rank last. */
    private fun <T> preferred(rows: List<T>, sourceOf: (T) -> String): List<T> {
        val best = rows.minByOrNull { rank(sourceOf(it)) } ?: return emptyList()
        return rows.filter { sourceOf(it) == sourceOf(best) }
    }

    private fun rank(source: String): Int = preferredSources.indexOf(source).takeIf { it >= 0 } ?: preferredSources.size

    companion object {
        /**
         * The metrics behind the v0.1 Health Connect reads, in diagnostics order. Exercise is added after them. Keep in step
         * with the permission set when reads are added.
         */
        val V01_DIAGNOSTIC_METRICS: List<MetricId> =
            listOf(
                MetricId.STEPS,
                MetricId.DISTANCE,
                MetricId.HEART_RATE,
                MetricId.OXYGEN_SATURATION,
                MetricId.SLEEP_DURATION,
                MetricId.WEIGHT
            )

        private fun aggregation(metric: MetricId) = MetricCatalog[metric].aggregation

        private fun totalOf(row: DailyTotalEntity): Pair<LocalDate, Double> = LocalDate.ofEpochDay(row.localEpochDay) to row.value

        private fun rangeOf(row: DailyRangeEntity): Pair<LocalDate, DailyRange> =
            LocalDate.ofEpochDay(row.localEpochDay) to DailyRange(row.min, row.max, row.average, row.sampleCount)
    }
}
