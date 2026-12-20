package dev.baker272.vitals.core.model

import java.time.Instant

/** A kind of Health Connect data the diagnostics screen reports on. Workouts are not a [MetricId], so they get their own case. */
sealed interface DiagnosticsSubject {
    /** A metric read from the source. */
    data class Metric(val id: MetricId) : DiagnosticsSubject

    /** Exercise sessions, shown on the Workouts screen. */
    data object Exercise : DiagnosticsSubject
}

/** How many cached workouts carry one raw source exercise type code. A code names a kind of activity, never a reading. */
data class ExerciseTypeCount(val code: Int, val count: Int)

/**
 * What the cache holds for one kind of data, so the owner can check it against Health Connect's own data view.
 *
 * Contains counts and times only, never readings.
 *
 * @property availability why the data can or cannot be shown. For [DiagnosticsSubject.Exercise] the permission state is not
 *   known yet, so it is only [MetricAvailability.AVAILABLE] or [MetricAvailability.NO_DATA].
 * @property daysWithData30d number of local days in the last 30 (today included) with at least one cached value. It counts
 *   days, not records, because totals and ranges are cached per day.
 * @property newestRecord end of the most recent cached record, or null when no individual record is cached.
 * @property origins distinct writers of the cached records, without repeats.
 * @property exerciseTypes for [DiagnosticsSubject.Exercise] only: the raw exercise type codes of cached workouts, most common
 *   first, so an unmapped type can be found and mapped.
 */
data class RecordDiagnostics(
    val subject: DiagnosticsSubject,
    val availability: MetricAvailability,
    val daysWithData30d: Int,
    val newestRecord: Instant?,
    val origins: List<DataOrigin>,
    val exerciseTypes: List<ExerciseTypeCount> = emptyList()
) {
    init {
        require(daysWithData30d in 0..RecordDiagnostics.DIAGNOSTICS_WINDOW_DAYS) { "daysWithData30d must be within the window" }
    }

    companion object {
        /** Length of the diagnostics window in local days. */
        const val DIAGNOSTICS_WINDOW_DAYS: Int = 30
    }
}
