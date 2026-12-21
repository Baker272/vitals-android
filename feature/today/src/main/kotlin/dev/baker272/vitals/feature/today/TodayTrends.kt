package dev.baker272.vitals.feature.today

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.UsualRange
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.domain.insights.DriftSummaries
import java.time.LocalDate

private const val TREND_DAYS = 7
private const val MIN_TREND_VALUES = 2

/**
 * The last [TREND_DAYS] days for a card's sparkline, or null when fewer than two days have a value and there is no shape to
 * show. Running totals leave today out because it is still growing and would always look like a dip.
 */
internal fun trendOf(series: DailySeries, today: LocalDate, includeToday: Boolean, band: UsualRange?): ChartData? {
    val days = series.days.filter { if (includeToday) it.date <= today else it.date < today }.takeLast(TREND_DAYS)
    if (days.count { it is DailyValue.Present } < MIN_TREND_VALUES) return null
    return ChartData.from(DailySeries(series.metric, days), band)
}

/** [trendOf] with the metric's usual range as the faint band, when it has one. */
internal fun trendWithUsual(series: DailySeries, metric: MetricId, today: LocalDate, includeToday: Boolean): ChartData? {
    val baseline = DriftSummaries.of(series, MetricCatalog[metric], today)?.baseline
    return trendOf(series, today, includeToday, baseline?.let { UsualRange(it.low, it.high) })
}

/** Every present day moved down by [usual], so a series of absolute values becomes a series of differences. */
internal fun DailySeries.shiftedBy(usual: Double): DailySeries = DailySeries(
    metric,
    days.map { day ->
        when (day) {
            is DailyValue.Present -> day.copy(value = day.value - usual, min = day.min?.minus(usual), max = day.max?.minus(usual))
            is DailyValue.Missing -> day
        }
    }
)

/** Samsung's own scores. They are shown as Samsung computed them and are never compared with a usual range. */
internal val SAMSUNG_SCORES: Set<MetricId> = setOf(MetricId.ENERGY_SCORE, MetricId.SLEEP_SCORE)
