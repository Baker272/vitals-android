package dev.baker272.vitals.feature.today

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.common.DisplayValue
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.WorkoutCategory

/** Everything the Today screen shows. Text is already formatted for the owner's unit system. */
data class TodayUiState(val dateText: String, val updatedText: String, val syncFailed: Boolean, val cards: List<TodayCard>) {
    /** Builders for [TodayUiState]. */
    companion object {
        /** Shown for the first frame, before the cache has answered. */
        val Loading = TodayUiState(dateText = "", updatedText = "", syncFailed = false, cards = emptyList())
    }
}

/** The cards on Today, in display order. */
enum class TodayCardId {
    STEPS,
    DISTANCE,
    ACTIVE_MINUTES,
    HEART_RATE,
    BLOOD_OXYGEN,
    SLEEP,
    WEIGHT,
    WORKOUTS,

    /** Samsung's own energy score. Only while Tier 2 is on. */
    ENERGY_SCORE,

    /** Samsung's own sleep score. Only while Tier 2 is on. */
    SLEEP_SCORE,

    /** Skin temperature as a difference from the owner's usual, never an absolute. Only while Tier 2 is on. */
    SKIN_TEMPERATURE,

    /** Time active today, as Samsung records it. Only while Tier 2 is on. */
    ACTIVE_TIME,

    /** Floors climbed today. Only while Tier 2 is on. */
    FLOORS_CLIMBED
}

/** Where tapping a card goes. */
sealed interface OpenTarget {
    /** The detail screen for one metric. */
    data class Metric(val id: MetricId) : OpenTarget

    /** The sleep tab. */
    data object Sleep : OpenTarget

    /** The workouts tab. */
    data object Workouts : OpenTarget
}

/**
 * One card.
 *
 * @property source where the number came from, for the "?" bubble. Null for totals, which Health Connect combines across apps.
 */
data class TodayCard(
    val id: TodayCardId,
    val content: CardContent,
    val drift: DriftInfo? = null,
    val trend: ChartData? = null,
    val source: String? = null,
    val target: OpenTarget? = null
)

/** What a card shows. Missing data is a state, never a zero. */
sealed interface CardContent {
    /** A number with an optional line of context. */
    data class Value(val value: DisplayValue, val detail: CardDetail? = null) : CardContent

    /** Today's workouts, newest first. */
    data class Workouts(val lines: List<WorkoutLine>) : CardContent

    /** Permission is granted but nothing has been recorded yet. */
    data object NoData : CardContent

    /** The read permission is missing. The card degrades quietly and is never nagged about. */
    data object PermissionMissing : CardContent

    /** This phone's data source cannot provide the metric. */
    data object Unavailable : CardContent
}

/** The context line under a number. Composables turn each into a sentence. */
sealed interface CardDetail {
    /** A running total for today. */
    data object SoFarToday : CardDetail

    /** The latest heart rate reading with the day's [low] and [high]. */
    data class HeartRateRange(val latestAt: String, val low: String, val high: String) : CardDetail

    /** A reading from [day], shown when there is none from today. */
    data class RecordedOn(val day: String) : CardDetail

    /** A difference from the owner's usual, recorded on [day]. */
    data class DifferenceFromUsual(val day: String) : CardDetail

    /** Last night's sleep ended at [time]. */
    data class WokeAt(val time: String) : CardDetail

    /** Workout minutes across [count] workouts. */
    data class AcrossWorkouts(val count: Int) : CardDetail

    /** A day with no workouts yet, which is a real zero and not missing data. */
    data object NoWorkoutsToday : CardDetail
}

/** One workout in the Today list. */
data class WorkoutLine(val category: WorkoutCategory, val title: String?, val duration: String, val startedAt: String)

/** Where a reading sits against the owner's own usual range. Neutral words only, never a verdict. */
enum class DriftKind {
    STEADY,
    ABOVE,
    BELOW,

    /** Too few days to build a usual range yet. */
    LEARNING
}

/**
 * The badge on a card and the explanation behind it.
 *
 * @property usual the usual range as text, such as "6 h 40 min to 8 h 5 min". Null while [DriftKind.LEARNING].
 * @property windowDays how many days the usual range is built from.
 */
data class DriftInfo(val kind: DriftKind, val usual: String?, val windowDays: Int)
