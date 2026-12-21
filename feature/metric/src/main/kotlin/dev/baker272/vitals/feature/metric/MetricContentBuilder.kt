package dev.baker272.vitals.feature.metric

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.DonutContent
import dev.baker272.vitals.core.charts.DonutSlices
import dev.baker272.vitals.core.charts.PartsOfDay
import dev.baker272.vitals.core.charts.UsualRange
import dev.baker272.vitals.core.charts.UsualRingContent
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.HeartRateBand
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.domain.insights.DriftSummaries
import java.time.LocalDate
import java.util.Locale

/** Metrics that never show a usual range or badge: no thresholds, nothing that could read as an alarm. */
internal val NO_USUAL_RANGE =
    setOf(MetricId.HEART_RATE, MetricId.OXYGEN_SATURATION, MetricId.ENERGY_SCORE, MetricId.SLEEP_SCORE, MetricId.SKIN_TEMPERATURE)

/** Metrics only Samsung Health provides (Tier 2). They exist on screen only while the repository lists them as extra. */
internal val TIER2_ONLY =
    setOf(MetricId.ENERGY_SCORE, MetricId.SLEEP_SCORE, MetricId.SKIN_TEMPERATURE, MetricId.FLOORS_CLIMBED, MetricId.ACTIVE_TIME)

/** The title a metric carries on screen. Samsung's own scores say so in their name. */
internal fun titleOf(metric: MetricId): String = when (metric) {
    MetricId.ENERGY_SCORE -> "Samsung energy score"
    MetricId.SLEEP_SCORE -> "Samsung sleep score"
    MetricId.ACTIVE_TIME -> "Samsung active time"
    else -> MetricCatalog[metric].label
}

/** Builds [MetricContent] from cached data. Pure, so every rule is unit tested. */
@Suppress("TooManyFunctions")
internal class MetricContentBuilder(
    private val metric: MetricId,
    private val today: LocalDate,
    private val text: ValueText,
    private val locale: Locale,
    private val unit: MetricUnit = MetricCatalog[metric].unit
) {
    private val descriptor = MetricCatalog[metric]
    private val title = titleOf(metric)

    /**
     * @param series at least [MetricRange.MONTH] days ending today, so drift has history to judge against.
     * @param readings individual readings, newest last. Used for the Day list and the source line.
     * @param heartRateBands today's time per heart rate band. Only the heart rate Day view reads it.
     */
    fun build(
        range: MetricRange,
        series: DailySeries,
        readings: List<Measurement>,
        updatedText: String,
        heartRateBands: List<HeartRateBand> = emptyList()
    ): MetricUiState {
        val present = series.days.filterIsInstance<DailyValue.Present>()
        val shown =
            if (range == MetricRange.DAY) present.takeLast(1) else present.filter { it.date > today.minusDays(range.days.toLong()) }
        if (present.isEmpty() || shown.isEmpty()) return MetricUiState.NoData(title, range, updatedText)

        val summary = if (metric in NO_USUAL_RANGE) null else DriftSummaries.of(series, descriptor, today)
        val usualRange = summary?.baseline?.let { UsualRange(it.low, it.high) }
        val latest = shown.last()
        val headline =
            if (range == MetricRange.DAY) {
                Headline(
                    HeadlineKind.LATEST,
                    text.format(unit, latest.value),
                    TimeText.day(latest.date, locale),
                    latest.date == today,
                    1
                )
            } else {
                Headline(HeadlineKind.AVERAGE, text.format(unit, shown.map { it.value }.average()), null, false, range.days)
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
                title = title,
                unit = unit,
                range = range,
                headline = headline,
                chart = chart,
                status = summary?.status,
                usual = summary?.baseline?.let { UsualRangeInfo(text.range(unit, it.low, it.high), summary.windowDays) },
                stats = stats(range, shown, latest),
                readings = if (range == MetricRange.DAY) readingLines(readings, latest.date) else emptyList(),
                source = sourceText(readings),
                updatedText = updatedText,
                dayChart = if (range == MetricRange.DAY) dayChart(latest, readings, usualRange, heartRateBands) else null
            )
        )
    }

    /**
     * Steps and distance split the day into parts of the day, when the cache holds readings for it. Every other metric
     * with a usual range gets the ring. Heart rate and blood oxygen have no usual range and the cache keeps no heart rate
     * durations, so they get no circle and keep the readings list. Heart rate gets its bands donut for today when it has time in bands.
     */
    private fun dayChart(
        latest: DailyValue.Present,
        readings: List<Measurement>,
        usual: UsualRange?,
        bands: List<HeartRateBand>
    ): DayChart? {
        val parts = if (descriptor.aggregation == AggregationKind.SUM) partsOfDay(latest, readings) else null
        val heart = if (metric == MetricId.HEART_RATE && latest.date == today) heartRateDonut(bands) else null
        return when {
            parts != null -> DayChart.Donut(parts)
            heart != null -> DayChart.Donut(heart)
            usual != null -> DayChart.Ring(ring(latest, usual))
            else -> null
        }
    }

    private fun heartRateDonut(bands: List<HeartRateBand>): DonutContent? =
        if (bands.any { !it.time.isZero }) DonutSlices.heartRateBands(bands) else null

    private fun partsOfDay(latest: DailyValue.Present, readings: List<Measurement>): DonutContent? {
        val day = readings.filter { it.start.localDate == latest.date && it.value > 0.0 }
        val raw = DoubleArray(PART_COUNT)
        day.forEach { raw[partIndex(it)] += it.value }
        val rawTotal = raw.sum()
        if (rawTotal <= 0.0 || latest.value <= 0.0) return null
        // Rows from several writers can overlap, so only the shares are used and the day total stays Health Connect's own.
        val scaled = raw.map { it / rawTotal * latest.value }
        val label = title
        val display = text.format(unit, latest.value)
        return DonutSlices.partsOfDay(
            title = label,
            unitLabel = display.unit.ifEmpty { label.lowercase(locale) },
            parts = PartsOfDay(scaled[0], scaled[1], scaled[2])
        ) { text.format(unit, it).number }
    }

    private fun partIndex(reading: Measurement): Int {
        val hour = reading.start.instant.atOffset(reading.start.zoneOffset).hour
        return when {
            hour < AFTERNOON_HOUR -> 0
            hour < EVENING_HOUR -> 1
            else -> 2
        }
    }

    private fun ring(latest: DailyValue.Present, usual: UsualRange): UsualRingContent {
        val display = text.format(unit, latest.value)
        return UsualRingContent(
            title = title,
            value = latest.value,
            usualLow = usual.low,
            usualHigh = usual.high,
            valueText = display.text,
            centerLabel = title.lowercase(locale),
            usualText = "Usual range ${text.range(unit, usual.low, usual.high)}",
            centerValue = display.number
        )
    }

    private fun stats(range: MetricRange, shown: List<DailyValue.Present>, latest: DailyValue.Present): List<Stat> {
        fun fmt(value: Double) = text.format(unit, value).text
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

    /** Skin temperature never lists readings: each would be an absolute value, and it is shown only as a difference. */
    private fun readingLines(readings: List<Measurement>, day: LocalDate): List<ReadingLine> = if (metric == MetricId.SKIN_TEMPERATURE) {
        emptyList()
    } else {
        dayReadings(readings, day)
    }

    private fun dayReadings(readings: List<Measurement>, day: LocalDate): List<ReadingLine> = readings
        .filter { it.start.localDate == day }
        .takeLast(MAX_READINGS)
        .reversed()
        .map { ReadingLine(TimeText.timeOfDay(it.end.instant, it.end.zoneOffset, locale), text.format(unit, it.value).text) }

    /** Totals read through aggregates with several writers have no single source, so they fall back to the combined line. */
    private fun sourceText(readings: List<Measurement>): String? {
        val origins = sources(readings)
        return if (descriptor.aggregation == AggregationKind.SUM && origins.size > 1) null else OriginText.describeAll(origins)
    }

    private fun sources(readings: List<Measurement>): List<DataOrigin> = readings.takeLast(MAX_READINGS).map { it.origin }.distinct()

    private companion object {
        const val MAX_READINGS = 24
        const val PART_COUNT = 3
        const val AFTERNOON_HOUR = 12
        const val EVENING_HOUR = 18
    }
}
