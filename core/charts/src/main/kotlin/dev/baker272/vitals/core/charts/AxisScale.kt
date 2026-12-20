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
        fun of(range: ClosedFloatingPointRange<Double>): AxisScale {
            val span = (range.endInclusive - range.start).coerceAtLeast(EPSILON)
            val step = niceStep(span / TARGET_TICKS)
            val min = floor(range.start / step + EPSILON) * step
            val max = ceil(range.endInclusive / step - EPSILON) * step
            return AxisScale(min, if (max > min) max else min + step, step)
        }

        private fun niceStep(raw: Double): Double {
            val power = 10.0.pow(floor(log10(abs(raw))))
            val multiple = NICE_MULTIPLES.first { it * power >= raw - EPSILON }
            return multiple * power
        }
    }
}
