package dev.baker272.vitals.feature.sleep

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.SleepLane
import dev.baker272.vitals.core.charts.SleepTimeline
import dev.baker272.vitals.domain.insights.DriftStatus

/** How many nights the trend chart covers. */
enum class SleepRange(val days: Int) {
    /** The last seven nights. */
    WEEK(WEEK_DAYS),

    /** The last thirty nights. */
    MONTH(MONTH_DAYS)
}

private const val WEEK_DAYS = 7
private const val MONTH_DAYS = 30

/** One night in the picker. [wokeText] is the day the owner woke up, such as "Tue 8 Dec". */
data class NightChoice(val id: String, val wokeText: String, val asleepText: String)

/** Time in one stage, for the stage list. */
data class StageTotal(val lane: SleepLane, val text: String)

/**
 * The selected night.
 *
 * @property asleepText time asleep, such as "7 h 42 min".
 * @property inBedText time from start to end of the session.
 * @property source the app that wrote the session, never a device.
 */
data class NightDetail(
    val id: String,
    val wokeText: String,
    val isLastNight: Boolean,
    val asleepText: String,
    val inBedText: String,
    val timeline: SleepTimeline,
    val stages: List<StageTotal>,
    val source: String
)

/** The usual range for time asleep, in words. */
data class UsualSleep(val text: String, val windowDays: Int)

/** Everything the sleep screen shows once data has loaded. */
data class SleepContent(
    val night: NightDetail,
    val nights: List<NightChoice>,
    val range: SleepRange,
    val trend: ChartData,
    val status: DriftStatus?,
    val usual: UsualSleep?,
    val updatedText: String
)

/** What the screen is showing. Missing data is a state, never a zero. */
sealed interface SleepUiState {
    /** The cache has not answered yet. */
    data object Loading : SleepUiState

    /** Permission is missing. Sleep degrades quietly. */
    data object PermissionMissing : SleepUiState

    /** No sleep sessions in the readable window. */
    data object NoData : SleepUiState

    /** Data to show. */
    data class Ready(val content: SleepContent) : SleepUiState
}
