package dev.baker272.vitals.feature.metric

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.DonutContent
import dev.baker272.vitals.core.charts.UsualRingContent
import dev.baker272.vitals.core.common.DisplayValue
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.domain.insights.DriftStatus
import kotlinx.serialization.Serializable

/** Navigation route for one metric's detail screen. The key is [MetricId.key]. */
@Serializable
data class MetricRoute(val key: String) {
    /** Names of the route's arguments, which navigation also uses as [androidx.lifecycle.SavedStateHandle] keys. */
    companion object {
        /** The argument that carries [MetricId.key]. It must match the property name above. */
        const val KEY_ARGUMENT = "key"
    }
}

/** The period shown on screen: a readable [label] and whether paging forward is possible. */
data class PeriodUi(val label: String, val canGoNext: Boolean)

/** How far back the screen looks. */
enum class MetricRange(val days: Int) {
    /** The latest day with data. */
    DAY(1),

    /** The last seven days. */
    WEEK(WEEK_DAYS),

    /** The last thirty days. */
    MONTH(MONTH_DAYS)
}

private const val WEEK_DAYS = 7
private const val MONTH_DAYS = 30

/** What the headline number is. */
enum class HeadlineKind {
    /** The latest day's value. */
    LATEST,

    /** The average of the days that have data. */
    AVERAGE
}

/** The big number at the top. [dayText] is the day of a [HeadlineKind.LATEST] value, such as "Tue 8 Dec", unless [isToday]. */
data class Headline(val kind: HeadlineKind, val value: DisplayValue, val dayText: String?, val isToday: Boolean, val days: Int)

/** The rows under the chart. */
enum class StatKind {
    TOTAL,
    AVERAGE,
    LOWEST,
    HIGHEST,
    DAYS_WITH_DATA
}

/** One labelled figure. */
data class Stat(val kind: StatKind, val text: String)

/** One reading in the Day view, newest first. */
data class ReadingLine(val time: String, val value: String)

/** The usual range in words, for the "?" bubble and the chart band. */
data class UsualRangeInfo(val text: String, val windowDays: Int)

/** Everything the metric detail screen shows once data has loaded. */
data class MetricContent(
    val metric: MetricId,
    val title: String,
    val unit: MetricUnit,
    val range: MetricRange,
    val headline: Headline,
    val chart: ChartData?,
    val status: DriftStatus?,
    val usual: UsualRangeInfo?,
    val stats: List<Stat>,
    val readings: List<ReadingLine>,
    val source: String?,
    val updatedText: String,
    val dayChart: DayChart? = null
)

/** The circular chart of the Day view. Week and Month keep bars and lines. */
sealed interface DayChart {
    /** Today against the usual range. */
    data class Ring(val content: UsualRingContent) : DayChart

    /** A donut of parts of the day. */
    data class Donut(val content: DonutContent) : DayChart
}

/** What the screen is showing. Missing data is a state, never a zero. */
sealed interface MetricUiState {
    /** The cache has not answered yet. */
    data object Loading : MetricUiState

    /** The route named a metric this version does not know. */
    data object UnknownMetric : MetricUiState

    /** Permission is missing. The metric degrades quietly. */
    data class PermissionMissing(val title: String) : MetricUiState

    /** Nothing recorded in the readable window. */
    data class NoData(val title: String, val range: MetricRange, val updatedText: String) : MetricUiState

    /** Data to show. */
    data class Ready(val content: MetricContent) : MetricUiState
}
