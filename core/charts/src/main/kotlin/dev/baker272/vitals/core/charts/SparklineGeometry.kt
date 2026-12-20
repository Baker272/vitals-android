package dev.baker272.vitals.core.charts

/** A point in the unit square: [x] runs left to right and [y] runs top to bottom, both from 0 to 1. */
data class UnitPoint(val x: Float, val y: Float)

/** A short dashed link across one missing day, from the last point before it to the first point after it. */
data class Bridge(val from: UnitPoint, val to: UnitPoint)

/**
 * Where a sparkline's marks sit, as fractions of its width and height.
 *
 * [lines] holds one polyline per run of consecutive days, so a missing day is a break and never a slope. A run of a
 * single day cannot make a line, so it is in [dots]. A gap of exactly one missing day is also joined by a dashed
 * [bridges] entry so the eye can follow the trend, while longer gaps stay open. There is no usual range band: at this
 * size it read as a dark block.
 */
data class SparklineGeometry(val lines: List<List<UnitPoint>>, val dots: List<UnitPoint>, val bridges: List<Bridge>) {
    /** Whether there is anything to draw. */
    val isEmpty: Boolean get() = lines.isEmpty() && dots.isEmpty()

    /** Builders for [SparklineGeometry]. */
    companion object {
        /** Fraction of the height kept clear at the top and bottom so strokes and dots are not clipped. */
        private const val EDGE_MARGIN = 0.08f

        /**
         * Lays out [data] for a sparkline. The y range is the present values, padded a little, so the shape fills the box.
         * Sparklines show shape only, so totals are not zero based.
         */
        fun of(data: ChartData): SparklineGeometry {
            val lastIndex = (data.points.size - 1).coerceAtLeast(1)
            val values = data.presentValues
            val low = values.minOrNull() ?: 0.0
            val span = ((values.maxOrNull() ?: 1.0) - low).takeIf { it > 0.0 } ?: 1.0

            fun y(value: Double): Float {
                val fraction = ((value - low) / span).toFloat()
                return EDGE_MARGIN + (1f - 2 * EDGE_MARGIN) * (1f - fraction)
            }

            fun point(index: Int, value: Double) = UnitPoint(index.toFloat() / lastIndex, y(value))

            val lines = mutableListOf<List<UnitPoint>>()
            val dots = mutableListOf<UnitPoint>()
            val bridges = mutableListOf<Bridge>()
            var previous: List<UnitPoint>? = null
            var previousEnd = -1
            data.segments().forEach { segment ->
                val points = segment.values.mapIndexed { offset, value -> point(segment.startIndex + offset, value) }
                if (points.size == 1) dots += points.single() else lines += points
                // Exactly one missing day between two runs gets a dashed bridge.
                if (previous != null && segment.startIndex - previousEnd == 2) bridges += Bridge(previous.last(), points.first())
                previous = points
                previousEnd = segment.startIndex + segment.values.size - 1
            }
            return SparklineGeometry(lines, dots, bridges)
        }
    }
}
