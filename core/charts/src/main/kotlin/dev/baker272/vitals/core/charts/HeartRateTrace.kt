package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
import java.time.Duration

/**
 * Where a workout heart rate line sits, as fractions of the chart's width and height.
 *
 * Readings come every 10 seconds when the watch had one, so a hole is a missing reading. A hole longer than [MAX_GAP]
 * breaks the line and is never drawn as a slope. A run of one reading cannot make a line, so it is in [dots].
 *
 * @property lines one polyline per unbroken run
 * @property dots single readings with nothing close beside them
 * @property minBpm lowest reading, rounded down to a whole bpm
 * @property maxBpm highest reading, rounded up to a whole bpm
 * @property length time from the workout start to the last reading
 */
data class HeartRateTrace(
    val lines: List<List<UnitPoint>>,
    val dots: List<UnitPoint>,
    val minBpm: Int,
    val maxBpm: Int,
    val length: Duration
) {
    /** Whether there is anything to draw. */
    val isEmpty: Boolean get() = lines.isEmpty() && dots.isEmpty()

    /** Builders for [HeartRateTrace]. */
    companion object {
        /** Longest hole that still joins two readings. Readings are 10 seconds apart, so this allows two missing steps. */
        val MAX_GAP: Duration = Duration.ofSeconds(30)

        private const val EDGE_MARGIN = 0.08f

        /** An empty trace. */
        val Empty = HeartRateTrace(emptyList(), emptyList(), 0, 0, Duration.ZERO)

        /** Lays out [points] in any order. Readings that are not finite or are not above zero are ignored. */
        fun of(points: List<WorkoutHeartRatePoint>): HeartRateTrace {
            val sorted = points.filter { it.bpm.isFinite() && it.bpm > 0.0 && !it.offset.isNegative }.sortedBy { it.offset }
            if (sorted.isEmpty()) return Empty
            val low = Math.floor(sorted.minOf { it.bpm }).toInt()
            val high = Math.ceil(sorted.maxOf { it.bpm }).toInt()
            val length = sorted.last().offset
            val spanMs = length.toMillis().coerceAtLeast(1L).toFloat()
            val bpmSpan = (high - low).coerceAtLeast(1).toFloat()

            fun unit(point: WorkoutHeartRatePoint) = UnitPoint(
                x = point.offset.toMillis() / spanMs,
                y = EDGE_MARGIN + (1f - 2 * EDGE_MARGIN) * (1f - ((point.bpm.toFloat() - low) / bpmSpan))
            )

            val runs = mutableListOf<MutableList<WorkoutHeartRatePoint>>()
            sorted.forEach { point ->
                val run = runs.lastOrNull()
                if (run != null && point.offset - run.last().offset <= MAX_GAP) run += point else runs += mutableListOf(point)
            }
            return HeartRateTrace(
                lines = runs.filter { it.size > 1 }.map { run -> run.map(::unit) },
                dots = runs.filter { it.size == 1 }.map { unit(it.single()) },
                minBpm = low,
                maxBpm = high,
                length = length
            )
        }
    }
}
