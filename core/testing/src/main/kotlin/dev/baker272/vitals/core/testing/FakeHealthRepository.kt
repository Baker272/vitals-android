package dev.baker272.vitals.core.testing

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.data.repository.DailySeriesBuilder
import dev.baker272.vitals.data.repository.HealthRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * In-memory [HealthRepository] for feature tests, screenshots and emulator runs. Emits from [dataset] and updates whenever a
 * test changes it, [granted] or [syncStatus].
 */
class FakeHealthRepository(
    dataset: SyntheticDataset = SyntheticDatasets.normal(),
    granted: Set<MetricId> = MetricId.entries.toSet(),
    syncStatus: SyncStatus = SyncStatus.Idle(lastSuccess = null)
) : HealthRepository {
    /** Records shown. Set it to switch datasets mid-test. */
    val dataset = MutableStateFlow(dataset)

    /** Metrics with read access. Remove one to simulate a revoked permission. */
    val granted = MutableStateFlow(granted)

    private val status = MutableStateFlow(syncStatus)

    /** Number of [requestSync] calls. */
    var syncRequests: Int = 0
        private set

    override val syncStatus: Flow<SyncStatus> = status

    /** Sets the sync status emitted to observers. */
    fun setSyncStatus(value: SyncStatus) {
        status.value = value
    }

    override fun observeDailySeries(metric: MetricId, days: ClosedRange<LocalDate>): Flow<DailySeries> =
        combine(dataset, granted) { data, allowed ->
            when {
                metric !in allowed -> DailySeriesBuilder.build(metric, days, emptyList())
                metric == MetricId.SLEEP_DURATION -> DailySeriesBuilder.buildSleep(days, data.sleepSessions)
                else -> DailySeriesBuilder.build(metric, days, data.measurements)
            }
        }

    override fun observeMeasurements(metric: MetricId, days: ClosedRange<LocalDate>): Flow<List<Measurement>> =
        combine(dataset, granted) { data, allowed ->
            if (metric !in allowed) emptyList() else data.measurements.filter { it.metric == metric && it.start.localDate in days }
        }

    override fun observeSleepSessions(days: ClosedRange<LocalDate>): Flow<List<SleepSession>> = combine(dataset, granted) { data, allowed ->
        if (MetricId.SLEEP_DURATION !in allowed) emptyList() else data.sleepSessions.filter { it.end.localDate in days }
    }

    override fun observeWorkouts(days: ClosedRange<LocalDate>): Flow<List<WorkoutSession>> =
        dataset.map { data -> data.workouts.filter { it.start.localDate in days }.sortedByDescending { it.start.instant } }

    override fun observeAvailability(): Flow<Map<MetricId, MetricAvailability>> = combine(dataset, granted) { data, allowed ->
        val present = data.measurements.mapTo(mutableSetOf()) { it.metric }
        if (data.sleepSessions.isNotEmpty()) present += MetricId.SLEEP_DURATION
        MetricId.entries.associateWith {
            when {
                it !in allowed -> MetricAvailability.PERMISSION_MISSING
                it in present -> MetricAvailability.AVAILABLE
                else -> MetricAvailability.NO_DATA
            }
        }
    }

    override suspend fun requestSync() {
        syncRequests++
    }
}
