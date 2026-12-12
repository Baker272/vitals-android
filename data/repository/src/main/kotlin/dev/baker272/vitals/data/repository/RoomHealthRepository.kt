package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.entity.DailyRangeEntity
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.database.toModel
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.RunState
import dev.baker272.vitals.data.repository.sync.SyncRunner
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
    private val preferredSources: List<String> = listOf(HealthSyncer.HEALTH_CONNECT)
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

    private companion object {
        fun aggregation(metric: MetricId) = MetricCatalog[metric].aggregation

        fun totalOf(row: DailyTotalEntity): Pair<LocalDate, Double> = LocalDate.ofEpochDay(row.localEpochDay) to row.value

        fun rangeOf(row: DailyRangeEntity): Pair<LocalDate, DailyRange> =
            LocalDate.ofEpochDay(row.localEpochDay) to DailyRange(row.min, row.max, row.average, row.sampleCount)
    }
}
