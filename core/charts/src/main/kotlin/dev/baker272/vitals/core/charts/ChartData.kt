package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import java.time.LocalDate

/** One day on a chart. A null [value] means no data for the day, and the chart draws a gap. */
data class ChartPoint(val date: LocalDate, val value: Double?)

/**
 * The owner's usual range for a metric, in the metric's internal unit.
 *
 * Charts draw it as a quiet band behind the data. It carries no verdict about values inside or outside it.
 */
data class UsualRange(val low: Double, val high: Double) {
    init {
        require(low.isFinite() && high.isFinite()) { "range bounds must be finite" }
        require(low <= high) { "low must not exceed high" }
    }

    /** Whether [value] sits inside the range, edges included. */
    operator fun contains(value: Double): Boolean = value in low..high
}

/** A run of consecutive days that all have a value. [startIndex] is the index of the first day in [ChartData.points]. */
data class ChartSegment(val startIndex: Int, val values: List<Double>)

/**
 * Everything a chart needs to draw one metric: consecutive days, oldest first, and an optional usual range.
 *
 * Values are in the metric's internal unit. Charts never convert units; the caller passes a formatter that does.
 */
data class ChartData(val points: List<ChartPoint>, val usualRange: UsualRange? = null) {
    init {
        require(points.zipWithNext().all { (a, b) -> b.date == a.date.plusDays(1) }) {
            "points must be consecutive days, oldest first"
        }
        require(points.all { it.value?.isFinite() != false }) { "values must be finite" }
    }

    /** The days that have a value. */
    val presentValues: List<Double> get() = points.mapNotNull { it.value }

    /**
     * Splits the days into runs of consecutive present values. Drawing each run as its own line is how a missing day
     * becomes a gap instead of a line sloping through it.
     */
    fun segments(): List<ChartSegment> {
        val result = mutableListOf<ChartSegment>()
        var start = -1
        var run = mutableListOf<Double>()
        points.forEachIndexed { index, point ->
            val value = point.value
            if (value == null) {
                if (run.isNotEmpty()) result += ChartSegment(start, run)
                run = mutableListOf()
            } else {
                if (run.isEmpty()) start = index
                run += value
            }
        }
        if (run.isNotEmpty()) result += ChartSegment(start, run)
        return result
    }

    /**
     * The y range a chart should show: it always contains every value and the whole usual range band.
     *
     * Totals ([zeroBased], bars) start at zero so small differences are not exaggerated. Readings (lines) are padded
     * by [LINE_PADDING_SHARE] of their span on each side so points and band edges are not clipped.
     */
    fun yRange(zeroBased: Boolean): ClosedFloatingPointRange<Double> {
        val values = presentValues + listOfNotNull(usualRange?.low, usualRange?.high)
        val top = values.maxOrNull() ?: 1.0
        val bottom = values.minOrNull() ?: 0.0
        val pad = (top - bottom).takeIf { it > 0.0 }?.times(LINE_PADDING_SHARE) ?: 1.0
        return if (zeroBased) 0.0..(if (top > 0.0) top else 1.0) else (bottom - pad)..(top + pad)
    }

    /** [yRange] widened to round bounds with a round tick step, for the axis. Always contains [yRange]. */
    internal fun axisScale(zeroBased: Boolean, steps: DoubleArray? = null): AxisScale = AxisScale.of(yRange(zeroBased), steps)

    /** Builders for [ChartData]. */
    companion object {
        private const val LINE_PADDING_SHARE = 0.08

        /** Builds chart data from a stored daily series. [DailyValue.Missing] days become gaps, never zeros. */
        fun from(series: DailySeries, usualRange: UsualRange? = null): ChartData = ChartData(
            points = series.days.map { day ->
                ChartPoint(day.date, (day as? DailyValue.Present)?.value)
            },
            usualRange = usualRange
        )
    }
}
