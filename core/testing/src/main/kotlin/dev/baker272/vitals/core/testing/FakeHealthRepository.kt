package dev.baker272.vitals.core.testing

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DiagnosticsSubject
import dev.baker272.vitals.core.model.ExerciseTypeCount
import dev.baker272.vitals.core.model.HeartRateBucket
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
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
@Suppress("TooManyFunctions")
class FakeHealthRepository(
    dataset: SyntheticDataset = SyntheticDatasets.normal(),
    granted: Set<MetricId> = MetricId.entries.toSet(),
    syncStatus: SyncStatus = SyncStatus.Idle(lastSuccess = null),
    /** Samsung-only metrics this fake build carries. Empty, like every release build. */
    override var extraMetrics: Set<MetricId> = emptySet()
) : HealthRepository {
    /** Records shown. Set it to switch datasets mid-test. */
    val dataset = MutableStateFlow(dataset)

    /** Metrics with read access. Remove one to simulate a revoked permission. */
    val granted = MutableStateFlow(granted)

    /** Heart rate time per 5 bpm bucket for each day. Empty by default. */
    val heartRateBuckets = MutableStateFlow<Map<LocalDate, List<HeartRateBucket>>>(emptyMap())

    /** Heart rate readings returned for every workout. Empty by default. */
    val workoutHeartRate = MutableStateFlow<List<WorkoutHeartRatePoint>>(emptyList())

    /** Whether workouts may be read. Set false to simulate a revoked workout permission. */
    val workoutsGranted = MutableStateFlow(true)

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
        combine(dataset, workoutsGranted) { data, allowed ->
            if (allowed) data.workouts.filter { it.start.localDate in days }.sortedByDescending { it.start.instant } else emptyList()
        }

    override fun observeWorkoutsAllowed(): Flow<Boolean> = workoutsGranted

    override fun observeHeartRateBuckets(days: ClosedRange<LocalDate>): Flow<Map<LocalDate, List<HeartRateBucket>>> = heartRateBuckets

    override fun observeWorkoutHeartRate(workoutSourceId: String): Flow<List<WorkoutHeartRatePoint>> = workoutHeartRate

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

    /**
     * Diagnostics for the six v0.1 metrics and exercise. The 30 day window ends on the day of the newest record in
     * [dataset], so scripted datasets give the same answer whatever the date is.
     */
    override fun observeDiagnostics(): Flow<List<RecordDiagnostics>> = combine(dataset, granted, workoutsGranted) {
            data,
            allowed,
            workoutsAllowed
        ->
        val newestDay =
            (
                data.measurements.map { it.end.localDate } + data.sleepSessions.map { it.end.localDate } +
                    data.workouts.map { it.end.localDate }
                )
                .maxOrNull()
        fun inWindow(day: LocalDate) =
            newestDay != null && day <= newestDay && day > newestDay.minusDays(RecordDiagnostics.DIAGNOSTICS_WINDOW_DAYS.toLong())

        fun row(
            subject: DiagnosticsSubject,
            availability: MetricAvailability,
            days: Set<LocalDate>,
            newest: java.time.Instant?,
            origins: List<DataOrigin>
        ) = RecordDiagnostics(subject, availability, days.count(::inWindow), newest, origins.distinct())

        val metrics =
            listOf(
                MetricId.STEPS,
                MetricId.DISTANCE,
                MetricId.HEART_RATE,
                MetricId.OXYGEN_SATURATION,
                MetricId.SLEEP_DURATION,
                MetricId.WEIGHT
            )
        metrics.map { metric ->
            val subject = DiagnosticsSubject.Metric(metric)
            when {
                metric !in allowed -> row(subject, MetricAvailability.PERMISSION_MISSING, emptySet(), null, emptyList())

                metric == MetricId.SLEEP_DURATION -> {
                    val sessions = data.sleepSessions
                    row(
                        subject,
                        availabilityOf(sessions.isNotEmpty()),
                        sessions.map {
                            it.end.localDate
                        }.toSet(),
                        sessions.maxOfOrNull { it.end.instant },
                        sessions.map { it.origin }
                    )
                }

                else -> {
                    val readings = data.measurements.filter { it.metric == metric }
                    row(
                        subject,
                        availabilityOf(readings.isNotEmpty()),
                        readings.map {
                            it.start.localDate
                        }.toSet(),
                        readings.maxOfOrNull { it.end.instant },
                        readings.map { it.origin }
                    )
                }
            }
        } + data.workouts.let { workouts ->
            row(
                DiagnosticsSubject.Exercise,
                availabilityOf(workouts.isNotEmpty(), workoutsAllowed),
                workouts.map { it.start.localDate }.toSet(),
                workouts.maxOfOrNull { it.end.instant },
                workouts.map { it.origin }
            ).copy(exerciseTypes = exerciseTypeCounts(workouts))
        }
    }

    private fun availabilityOf(hasData: Boolean, allowed: Boolean = true) = when {
        !allowed -> MetricAvailability.PERMISSION_MISSING
        hasData -> MetricAvailability.AVAILABLE
        else -> MetricAvailability.NO_DATA
    }

    override suspend fun requestSync() {
        syncRequests++
    }
}

private fun exerciseTypeCounts(workouts: List<WorkoutSession>): List<ExerciseTypeCount> =
    workouts.groupingBy { it.sourceExerciseType }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
        .map { ExerciseTypeCount(it.key, it.value) }
