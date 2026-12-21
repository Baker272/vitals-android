package dev.baker272.vitals.feature.workouts

import dev.baker272.vitals.core.charts.HeartRateTrace
import dev.baker272.vitals.core.charts.ZoneBreakdown
import dev.baker272.vitals.core.model.WorkoutCategory

/** How a day heading reads. */
enum class DayLabel {
    TODAY,
    YESTERDAY,

    /** A date such as "Tue 8 Dec", carried in [WorkoutDay.dateText]. */
    DATE
}

/** One workout in the list. [title] is the source's own title when it wrote one. */
data class WorkoutRow(
    val id: String,
    val category: WorkoutCategory,
    val title: String?,
    val startedAt: String,
    val duration: String,
    val distance: String?
)

/** The workouts of one local day, newest first. */
data class WorkoutDay(val label: DayLabel, val dateText: String, val workouts: List<WorkoutRow>)

/** The figures a workout can carry. A figure the source did not write is left out, never shown as zero. */
enum class WorkoutStatKind {
    DISTANCE,
    PACE,
    SPEED,
    ACTIVE_CALORIES,
    AVERAGE_HEART_RATE,
    MAX_HEART_RATE
}

/** One labelled figure. */
data class WorkoutStat(val kind: WorkoutStatKind, val text: String)

/** How a workout's length sits against the owner's other workouts of the same kind. Describes only, never judges. */
enum class ComparisonDirection {
    LONGER,
    SHORTER,
    SIMILAR
}

/**
 * A workout's duration against the average of the owner's other workouts of the same category.
 *
 * @property difference how far apart they are, for example "4 min". Empty when [direction] is [ComparisonDirection.SIMILAR].
 * @property usual the average duration of the others, for example "19 min".
 */
data class WorkoutComparison(val direction: ComparisonDirection, val difference: String, val usual: String)

/**
 * Heart rate across one workout.
 *
 * @property trace the line, with holes in the data left open
 * @property zones time per band: Zone 1 to 5 when [byZones], plain bpm bands otherwise
 * @property byZones true only when the owner has set a max heart rate
 */
data class WorkoutHeartRate(val trace: HeartRateTrace, val zones: ZoneBreakdown, val byZones: Boolean)

/**
 * One workout in full.
 *
 * @property timeRange for example "6:00 pm to 6:30 pm".
 * @property comparison null when there are too few other workouts of the same category to compare with.
 * @property heartRate null when the workout has fewer than two heart rate readings.
 * @property source the app that wrote the workout, never a device.
 */
data class WorkoutDetail(
    val id: String,
    val category: WorkoutCategory,
    val title: String?,
    val dayText: String,
    val timeRange: String,
    val duration: String,
    val stats: List<WorkoutStat>,
    val comparison: WorkoutComparison?,
    val source: String,
    val heartRate: WorkoutHeartRate? = null
)

/** What the screen is showing. Missing data is a state, never a zero. */
sealed interface WorkoutsUiState {
    /** The cache has not answered yet. */
    data object Loading : WorkoutsUiState

    /** Health Connect does not allow this app to read workouts. */
    data object NotPermitted : WorkoutsUiState

    /** No workouts in the readable window. */
    data object Empty : WorkoutsUiState

    /**
     * Workouts to show. [selected] is the workout open in the detail pane: the chosen one, or the newest when nothing is
     * chosen. [detailOpen] is true only when the owner opened a workout, which is what the folded layout needs.
     */
    data class Ready(val days: List<WorkoutDay>, val selected: WorkoutDetail, val detailOpen: Boolean, val updatedText: String) :
        WorkoutsUiState
}
