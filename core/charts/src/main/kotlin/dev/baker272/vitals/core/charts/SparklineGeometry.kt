package dev.baker272.vitals.core.charts

/** A point in the unit square: [x] runs left to right and [y] runs top to bottom, both from 0 to 1. */
data class UnitPoint(val x: Float, val y: Float)

/**
 * Where a sparkline's marks sit, as fractions of its width and height.
 *
 * [lines] holds one polyline per run of consecutive days, so a missing day is a break and never a slope. A run of a
 * single day cannot make a line, so it is in [dots]. [band] is the usual range as top and bottom fractions, when there is
 * one.
 */
data class SparklineGeometry(val lines: List<List<UnitPoint>>, val dots: List<UnitPoint>, val band: ClosedFloatingPointRange<Float>?) {
    /** Whether there is anything to draw. */
    val isEmpty: Boolean get() = lines.isEmpty() && dots.isEmpty()

    /** Builders for [SparklineGeometry]. */
    companion object {
        /** Fraction of the height kept clear at the top and bottom so strokes and dots are not clipped. */
        private const val EDGE_MARGIN = 0.08f

        /**
         * Lays out [data] for a sparkline. The y range comes from [ChartData.yRange] for readings, so it always contains
         * every value and the whole usual range band. Sparklines show shape only, so totals are not zero based.
         */
        fun of(data: ChartData): SparklineGeometry {
            val lastIndex = (data.points.size - 1).coerceAtLeast(1)
            val range = data.yRange(zeroBased = false)
            val span = (range.endInclusive - range.start).takeIf { it > 0.0 } ?: 1.0

            fun y(value: Double): Float {
                val fraction = ((value - range.start) / span).toFloat()
                return EDGE_MARGIN + (1f - 2 * EDGE_MARGIN) * (1f - fraction)
            }

            fun point(index: Int, value: Double) = UnitPoint(index.toFloat() / lastIndex, y(value))

            val lines = mutableListOf<List<UnitPoint>>()
            val dots = mutableListOf<UnitPoint>()
            data.segments().forEach { segment ->
                val points = segment.values.mapIndexed { offset, value -> point(segment.startIndex + offset, value) }
                if (points.size == 1) dots += points.single() else lines += points
            }
            val band = data.usualRange?.let { y(it.high)..y(it.low) }
            return SparklineGeometry(lines, dots, band)
        }
    }
}
