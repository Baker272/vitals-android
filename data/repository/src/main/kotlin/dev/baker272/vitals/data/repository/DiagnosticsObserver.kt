package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.database.dao.DiagnosticsDao
import dev.baker272.vitals.core.database.dao.MetricOrigin
import dev.baker272.vitals.core.database.entity.OriginColumns
import dev.baker272.vitals.core.database.toModel
import dev.baker272.vitals.core.model.DiagnosticsSubject
import dev.baker272.vitals.core.model.ExerciseTypeCount
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Builds [RecordDiagnostics] from read-only counts and times in Room. Never reads a value. */
internal class DiagnosticsObserver(private val dao: DiagnosticsDao, private val diagnosticMetrics: List<MetricId>) {
    /** Diagnostics for [diagnosticMetrics] then exercise, over the local days from [fromDay] on. */
    fun observe(
        fromDay: Long,
        availabilities: Flow<Map<MetricId, MetricAvailability>>,
        workoutsGranted: Flow<Boolean?>
    ): Flow<List<RecordDiagnostics>> {
        val metrics =
            combine(dao.observeDaysWithData(fromDay), dao.observeNewest(), dao.observeOrigins()) { days, newest, origins ->
                Triple(days.associate { it.metric to it.days }, newest.associate { it.metric to it.newestEpochMs }, origins)
            }
        val sleep = combine(dao.observeSleepDays(fromDay), dao.observeSleepNewest(), dao.observeSleepOrigins(), ::Triple)
        val workouts =
            combine(
                combine(dao.observeWorkoutDays(fromDay), dao.observeWorkoutNewest(), dao.observeWorkoutOrigins(), ::Triple),
                dao.observeWorkoutTypes(),
                ::Pair
            )
        return combine(availabilities, metrics, sleep, workouts, workoutsGranted) {
                availability,
                (days, newest, origins),
                sleepRows,
                (workoutRows, workoutTypes),
                workoutAccess
            ->
            val metricRows =
                diagnosticMetrics.map { metric ->
                    val key = metric.key
                    if (metric == MetricId.SLEEP_DURATION) {
                        row(
                            DiagnosticsSubject.Metric(metric),
                            availability[metric],
                            sleepRows.first,
                            sleepRows.second,
                            sleepRows.third
                        )
                    } else {
                        row(
                            DiagnosticsSubject.Metric(metric),
                            availability[metric],
                            days[key] ?: 0,
                            newest[key],
                            origins.filter { it.metric == key }.map(MetricOrigin::origin)
                        )
                    }
                }
            val hasWorkouts = workoutRows.first > 0 || workoutRows.second != null
            val exerciseAvailability =
                when {
                    workoutAccess == false -> MetricAvailability.PERMISSION_MISSING
                    hasWorkouts -> MetricAvailability.AVAILABLE
                    else -> MetricAvailability.NO_DATA
                }
            metricRows +
                row(DiagnosticsSubject.Exercise, exerciseAvailability, workoutRows.first, workoutRows.second, workoutRows.third)
                    .copy(exerciseTypes = workoutTypes.map { ExerciseTypeCount(it.code, it.count) })
        }.distinctUntilChanged()
    }

    private fun row(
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
}
