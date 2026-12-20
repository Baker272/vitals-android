package dev.baker272.vitals.core.charts

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * A y axis with round bounds and a round tick [step], so the axis shows a handful of readable labels (about
 * [TARGET_TICKS]) instead of one per Vico default step.
 */
internal data class AxisScale(val min: Double, val max: Double, val step: Double) {
    companion object {
        /** About how many labels the axis should show. */
        const val TARGET_TICKS = 4
        private const val EPSILON = 1e-9
        private val NICE_MULTIPLES = doubleArrayOf(1.0, 2.0, 5.0, 10.0)

        /** Widens [range] to multiples of a nice step (1, 2 or 5 times a power of ten) that gives about [TARGET_TICKS] ticks. */
        fun of(range: ClosedFloatingPointRange<Double>, steps: DoubleArray? = null): AxisScale {
            val span = (range.endInclusive - range.start).coerceAtLeast(EPSILON)
            val step = steps?.let { fixedStep(span / TARGET_TICKS, it) } ?: niceStep(span / TARGET_TICKS)
            val min = floor(range.start / step + EPSILON) * step
            val max = ceil(range.endInclusive / step - EPSILON) * step
            return AxisScale(min, if (max > min) max else min + step, step)
        }

        /** Steps for a value in seconds: round minutes and hours, so a sleep axis reads 2 h, 4 h, 6 h and never 8 h 20 min. */
        val SECONDS_STEPS = doubleArrayOf(900.0, 1800.0, 3600.0, 7200.0, 10_800.0, 14_400.0, 21_600.0, 43_200.0, 86_400.0)

        private fun fixedStep(raw: Double, steps: DoubleArray): Double = steps.firstOrNull { it >= raw - EPSILON } ?: steps.last()

        private fun niceStep(raw: Double): Double {
            val power = 10.0.pow(floor(log10(abs(raw))))
            val multiple = NICE_MULTIPLES.first { it * power >= raw - EPSILON }
            return multiple * power
        }
    }
}
