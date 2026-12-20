package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.HeartRateBand
import dev.baker272.vitals.core.model.HeartRateBands
import dev.baker272.vitals.core.model.HeartRateBucket
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * The only way features read health data. Every Flow reads from the local cache, emits cached data straight away and
 * updates after each sync, so a failed sync never blanks a screen.
 */
@Suppress("TooManyFunctions") // The single read surface the UI uses; one function per kind of record.
interface HealthRepository {
    /** One value per local day in [days], with [dev.baker272.vitals.core.model.DailyValue.Missing] for days without data. */
    fun observeDailySeries(metric: MetricId, days: ClosedRange<LocalDate>): Flow<DailySeries>

    /** Raw readings of [metric] recorded on the local days in [days], oldest first. */
    fun observeMeasurements(metric: MetricId, days: ClosedRange<LocalDate>): Flow<List<Measurement>>

    /** Sleep sessions that end on the local days in [days], oldest first. */
    fun observeSleepSessions(days: ClosedRange<LocalDate>): Flow<List<SleepSession>>

    /** Workouts that start on the local days in [days], newest first. */
    fun observeWorkouts(days: ClosedRange<LocalDate>): Flow<List<WorkoutSession>>

    /** Availability of every metric, so screens can hide or quietly explain a missing one. */
    fun observeAvailability(): Flow<Map<MetricId, MetricAvailability>>

    /**
     * False only when workouts are known to be not allowed in Health Connect. True while access is unknown, so a screen
     * never reports a missing permission it has not checked.
     */
    fun observeWorkoutsAllowed(): Flow<Boolean>

    /**
     * What the cache holds per kind of data the app reads: availability, days with data in the last 30, newest record and
     * writing apps. Counts and times only, never values. Order is the order the diagnostics screen shows.
     */
    fun observeDiagnostics(): Flow<List<RecordDiagnostics>>

    /**
     * Metrics that only an extra source, such as Samsung Health (Tier 2), provides in this build. Empty while that source is
     * switched off, so screens never show a card for data the app cannot read.
     */
    val extraMetrics: Set<MetricId> get() = emptySet()

    /**
     * Heart rate during the workout with [workoutSourceId], in 10 second steps, oldest first. Empty when heart rate or workouts
     * are not readable or the workout had no readings.
     */
    fun observeWorkoutHeartRate(workoutSourceId: String): Flow<List<WorkoutHeartRatePoint>> = flowOf(emptyList())

    /** Time in each 5 bpm bucket per local day in [days], one source per day. Days with no readings are absent. */
    fun observeHeartRateBuckets(days: ClosedRange<LocalDate>): Flow<Map<LocalDate, List<HeartRateBucket>>> = flowOf(emptyMap())

    /**
     * Time in each heart rate band on [day]: Zone 1 to 5 when the owner set [maxHeartRate], plain bpm bands otherwise
     * (see [HeartRateBands]). Empty when the day has no readings.
     */
    fun observeDailyHeartRateBands(day: LocalDate, maxHeartRate: Double?): Flow<List<HeartRateBand>> =
        observeHeartRateBuckets(day..day).map { byDay -> byDay[day]?.let { HeartRateBands.split(it, maxHeartRate) }.orEmpty() }

    /** Current sync state, including when data was last updated. */
    val syncStatus: Flow<SyncStatus>

    /** Asks for a sync now. Returns once the request is queued, not when the sync finishes. */
    suspend fun requestSync()
}
