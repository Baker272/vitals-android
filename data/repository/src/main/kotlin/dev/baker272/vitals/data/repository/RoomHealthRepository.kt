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
import dev.baker272.vitals.core.model.HeartRateBucket
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.RunState
import dev.baker272.vitals.data.repository.sync.SyncRunner
import dev.baker272.vitals.data.samsunghealth.SamsungTierSource
import java.time.Clock
import java.time.Duration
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

    /** Cancels queued and running sync work and returns once none is left. A scheduler with nothing to cancel keeps the default. */
    suspend fun cancelAndAwait() = Unit
}

/**
 * [HealthRepository] backed by the Room cache that [HealthSyncer] fills. Every Flow reads only from Room, so cached data
 * stays on screen whatever the sync does.
 *
 * Several sources may hold values for the same metric and day, for example weight from Health Connect and from Samsung Health.
 * For each local day, only the rows of the most preferred source with data that day are shown, in the order
 * [defaultSourceOrder] gives for the metric, so one reading is never counted twice. The "?" bubble names the real origin of
 * whichever row wins.
 */
@Suppress("TooManyFunctions") // The single read surface the UI uses; one function per kind of record.
class RoomHealthRepository(
    private val database: VitalsDatabase,
    private val runner: SyncRunner,
    private val scheduler: SyncScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val diagnosticMetrics: List<MetricId> = V01_DIAGNOSTIC_METRICS,
    override val extraMetrics: Set<MetricId> = emptySet()
) : HealthRepository {
    private val diagnostics = DiagnosticsObserver(database.diagnosticsDao(), diagnosticMetrics)

    override fun observeDailySeries(metric: MetricId, days: ClosedRange<LocalDate>): Flow<DailySeries> {
        val from = days.start.toEpochDay()
        val to = days.endInclusive.toEpochDay()
        return when {
            metric == MetricId.SLEEP_DURATION -> observeSleepSessions(days).map { DailySeriesBuilder.buildSleep(days, it) }

            aggregation(metric) == AggregationKind.SUM ->
                combine(observeMeasurements(metric, days), database.dailyTotalDao().observe(metric.key, from, to)) { readings, totals ->
                    DailySeriesBuilder.build(
                        metric,
                        days,
                        readings,
                        totals = preferred(metric, totals, {
                            it.source
                        }, { it.localEpochDay }).associate(::totalOf)
                    )
                }

            aggregation(metric) == AggregationKind.RANGE ->
                database.dailyRangeDao().observe(metric.key, from, to).map { rows ->
                    DailySeriesBuilder.buildFromRanges(
                        metric,
                        days,
                        preferred(metric, rows, {
                            it.source
                        }, { it.localEpochDay }).associate(::rangeOf)
                    )
                }

            else -> observeMeasurements(metric, days).map { DailySeriesBuilder.build(metric, days, it) }
        }.distinctUntilChanged()
    }

    /** For RANGE metrics such as heart rate, only the latest reading is cached; use [observeDailySeries] for the days. */
    override fun observeMeasurements(metric: MetricId, days: ClosedRange<LocalDate>): Flow<List<Measurement>> = database
        .measurementDao()
        .observe(metric.key, days.start.toEpochDay(), days.endInclusive.toEpochDay())
        .map { rows -> preferred(metric, rows, { it.source }, { it.localEpochDay }).mapNotNull { it.toModel() } }

    override fun observeSleepSessions(days: ClosedRange<LocalDate>): Flow<List<SleepSession>> = database
        .sleepDao()
        .observe(days.start.toEpochDay(), days.endInclusive.toEpochDay())
        .map { rows -> rows.map { it.toModel() } }

    override fun observeWorkouts(days: ClosedRange<LocalDate>): Flow<List<WorkoutSession>> = database
        .workoutDao()
        .observe(days.start.toEpochDay(), days.endInclusive.toEpochDay())
        .map { rows -> rows.map { it.toModel() } }

    override fun observeWorkoutHeartRate(workoutSourceId: String): Flow<List<WorkoutHeartRatePoint>> = database
        .workoutHeartRateDao()
        .observeBySourceId(workoutSourceId)
        .map { rows ->
            val order = defaultSourceOrder(MetricId.HEART_RATE)
            val best = rows.minByOrNull { rank(order, it.source) }?.source
            rows.filter { it.source == best }.map { WorkoutHeartRatePoint(Duration.ofSeconds(it.offsetSeconds.toLong()), it.bpm) }
        }

    override fun observeHeartRateBuckets(days: ClosedRange<LocalDate>): Flow<Map<LocalDate, List<HeartRateBucket>>> = database
        .heartRateHistogramDao()
        .observe(days.start.toEpochDay(), days.endInclusive.toEpochDay())
        .map { rows ->
            preferred(MetricId.HEART_RATE, rows, { it.source }, { it.localEpochDay })
                .groupBy({ LocalDate.ofEpochDay(it.localEpochDay) }, { HeartRateBucket(it.bucketBpm, it.seconds) })
        }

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

    override fun observeWorkoutsAllowed(): Flow<Boolean> = runner.workoutsGranted.map { it != false }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeDiagnostics(): Flow<List<RecordDiagnostics>> = localDates(clock).flatMapLatest { today ->
        diagnostics.observe(
            today.toEpochDay() - (RecordDiagnostics.DIAGNOSTICS_WINDOW_DAYS - 1),
            observeAvailability(),
            runner.workoutsGranted
        )
    }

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

    /** For each local day, keeps the rows of the most preferred source that has any that day; unknown sources rank last. */
    private fun <T> preferred(metric: MetricId, rows: List<T>, sourceOf: (T) -> String, dayOf: (T) -> Long): List<T> {
        val order = defaultSourceOrder(metric)
        val bestByDay = rows.groupBy(dayOf).mapValues { (_, dayRows) -> dayRows.minOf { rank(order, sourceOf(it)) } }
        return rows.filter { rank(order, sourceOf(it)) == bestByDay.getValue(dayOf(it)) }
    }

    companion object {
        /**
         * Source order per metric. Health Connect comes first wherever it has data, because it deduplicates across writing
         * apps; Samsung Health (Tier 2) fills the days and metrics Health Connect lacks, such as weight entered only in
         * Samsung Health.
         */
        fun defaultSourceOrder(metric: MetricId): List<String> = when (metric) {
            MetricId.ENERGY_SCORE, MetricId.SLEEP_SCORE, MetricId.SKIN_TEMPERATURE, MetricId.ACTIVE_TIME -> listOf(SAMSUNG_HEALTH)
            else -> listOf(HealthSyncer.HEALTH_CONNECT, SAMSUNG_HEALTH)
        }

        /** Source key of Samsung Health (Tier 2) rows. */
        const val SAMSUNG_HEALTH = SamsungTierSource.SOURCE_KEY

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

        private fun rank(order: List<String>, source: String) = order.indexOf(source).takeIf { it >= 0 } ?: order.size

        private fun aggregation(metric: MetricId) = MetricCatalog[metric].aggregation

        private fun totalOf(row: DailyTotalEntity): Pair<LocalDate, Double> = LocalDate.ofEpochDay(row.localEpochDay) to row.value

        private fun rangeOf(row: DailyRangeEntity): Pair<LocalDate, DailyRange> =
            LocalDate.ofEpochDay(row.localEpochDay) to DailyRange(row.min, row.max, row.average, row.sampleCount)
    }
}
