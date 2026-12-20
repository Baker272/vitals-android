package dev.baker272.vitals.feature.metric

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.UsualRange
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.domain.insights.DriftSummaries
import java.time.LocalDate
import java.util.Locale

/** Metrics that never show a usual range or badge: no thresholds, nothing that could read as an alarm. */
internal val NO_USUAL_RANGE = setOf(MetricId.HEART_RATE, MetricId.OXYGEN_SATURATION)

/** Builds [MetricContent] from cached data. Pure, so every rule is unit tested. */
internal class MetricContentBuilder(
    private val metric: MetricId,
    private val today: LocalDate,
    private val text: ValueText,
    private val locale: Locale
) {
    private val descriptor = MetricCatalog[metric]

    /**
     * @param series at least [MetricRange.MONTH] days ending today, so drift has history to judge against.
     * @param readings individual readings, newest last. Used for the Day list and the source line.
     */
    fun build(range: MetricRange, series: DailySeries, readings: List<Measurement>, updatedText: String): MetricUiState {
        val present = series.days.filterIsInstance<DailyValue.Present>()
        val shown =
            if (range == MetricRange.DAY) present.takeLast(1) else present.filter { it.date > today.minusDays(range.days.toLong()) }
        if (present.isEmpty() || shown.isEmpty()) return MetricUiState.NoData(descriptor.label, range, updatedText)

        val summary = if (metric in NO_USUAL_RANGE) null else DriftSummaries.of(series, descriptor, today)
        val usualRange = summary?.baseline?.let { UsualRange(it.low, it.high) }
        val latest = shown.last()
        val headline =
            if (range == MetricRange.DAY) {
                Headline(
                    HeadlineKind.LATEST,
                    text.format(descriptor.unit, latest.value),
                    TimeText.day(latest.date, locale),
                    latest.date == today,
                    1
                )
            } else {
                Headline(HeadlineKind.AVERAGE, text.format(descriptor.unit, shown.map { it.value }.average()), null, false, range.days)
            }
        val chart =
            if (range == MetricRange.DAY) {
                null
            } else {
                ChartData.from(DailySeries(metric, series.days.takeLast(range.days)), usualRange)
            }
        return MetricUiState.Ready(
            MetricContent(
                metric = metric,
                title = descriptor.label,
                range = range,
                headline = headline,
                chart = chart,
                status = summary?.status,
                usual = summary?.baseline?.let { UsualRangeInfo(text.range(descriptor.unit, it.low, it.high), summary.windowDays) },
                stats = stats(range, shown, latest),
                readings = if (range == MetricRange.DAY) readingLines(readings, latest.date) else emptyList(),
                source = sourceText(readings),
                updatedText = updatedText
            )
        )
    }

    private fun stats(range: MetricRange, shown: List<DailyValue.Present>, latest: DailyValue.Present): List<Stat> {
        fun fmt(value: Double) = text.format(descriptor.unit, value).text
        if (range == MetricRange.DAY) {
            val low = latest.min
            val high = latest.max
            return if (low != null &&
                high != null
            ) {
                listOf(Stat(StatKind.LOWEST, fmt(low)), Stat(StatKind.HIGHEST, fmt(high)))
            } else {
                emptyList()
            }
        }
        val values = shown.map { it.value }
        val isTotal = descriptor.aggregation == AggregationKind.SUM
        return listOfNotNull(
            if (isTotal) Stat(StatKind.TOTAL, fmt(values.sum())) else null,
            Stat(StatKind.AVERAGE, fmt(values.average())),
            Stat(StatKind.LOWEST, fmt(values.min())),
            Stat(StatKind.HIGHEST, fmt(values.max())),
            Stat(StatKind.DAYS_WITH_DATA, "${shown.size} of ${range.days}")
        )
    }

    private fun readingLines(readings: List<Measurement>, day: LocalDate): List<ReadingLine> = readings
        .filter { it.start.localDate == day }
        .takeLast(MAX_READINGS)
        .reversed()
        .map { ReadingLine(TimeText.timeOfDay(it.end.instant, it.end.zoneOffset, locale), text.format(descriptor.unit, it.value).text) }

    /** Totals read through aggregates with several writers have no single source, so they fall back to the combined line. */
    private fun sourceText(readings: List<Measurement>): String? {
        val origins = sources(readings)
        return if (descriptor.aggregation == AggregationKind.SUM && origins.size > 1) null else OriginText.describeAll(origins)
    }

    private fun sources(readings: List<Measurement>): List<DataOrigin> = readings.takeLast(MAX_READINGS).map { it.origin }.distinct()

    private companion object {
        const val MAX_READINGS = 24
    }
}
