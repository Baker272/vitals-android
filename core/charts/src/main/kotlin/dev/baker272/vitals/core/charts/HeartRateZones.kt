package dev.baker272.vitals.core.charts

import java.time.Duration

/** Time spent at one heart rate during a workout. [bpm] is in beats per minute. */
data class HeartRateSpan(val bpm: Double, val duration: Duration) {
    init {
        require(bpm.isFinite() && bpm >= 0.0) { "bpm must be finite and not negative" }
        require(!duration.isNegative) { "duration must not be negative" }
    }
}

/**
 * One zone of a zone bar. [lowBpm] is inclusive, [highBpm] exclusive, and the top zone has no upper bound.
 */
data class ZoneSlice(val number: Int, val lowBpm: Int, val highBpm: Int?, val duration: Duration) {
    /** "Zone 3". */
    val label: String get() = "Zone $number"

    /** "130 to 149 bpm", or "170 bpm and up" for the top zone. */
    val rangeText: String get() = if (highBpm == null) "$lowBpm bpm and up" else "$lowBpm to ${highBpm - 1} bpm"
}

/** Time per heart rate zone for one workout, from lowest to highest zone. */
data class ZoneBreakdown(val slices: List<ZoneSlice>) {
    /** Time across all zones. */
    val total: Duration get() = slices.fold(Duration.ZERO) { acc, slice -> acc + slice.duration }

    /** Builders for [ZoneBreakdown]. */
    companion object {
        /** Zone lower edges as a share of max heart rate. Zone 1 also holds everything below its edge. */
        private val EDGES = listOf(0.0, 0.6, 0.7, 0.8, 0.9)

        /**
         * Sorts [spans] into five zones of the owner's max heart rate: under 60%, 60 to 69%, 70 to 79%, 80 to 89% and
         * 90% and up. Zones describe where time was spent and carry no judgement of effort.
         */
        fun byMaxHeartRate(maxBpm: Int, spans: List<HeartRateSpan>): ZoneBreakdown {
            require(maxBpm > 0) { "maxBpm must be positive" }
            val lows = EDGES.map { Math.round(it * maxBpm).toInt() }
            val totals = Array(EDGES.size) { Duration.ZERO }
            spans.forEach { span ->
                val zone = lows.indexOfLast { span.bpm >= it }.coerceAtLeast(0)
                totals[zone] = totals[zone] + span.duration
            }
            return ZoneBreakdown(
                lows.mapIndexed { i, low -> ZoneSlice(i + 1, low, lows.getOrNull(i + 1), totals[i]) }
            )
        }
    }
}

/** Text for the zone bar. */
object ZoneText {
    /**
     * For example "Heart rate zones, 52 min in total. Zone 1 12 min, zone 2 20 min, zone 3 15 min, zone 4 5 min,
     * zone 5 none." Describes only.
     */
    fun summary(breakdown: ZoneBreakdown): String {
        if (breakdown.total.isZero) return "Heart rate zones, no heart rate data."
        val parts = breakdown.slices.joinToString(", ") {
            "zone ${it.number} ${if (it.duration.isZero) "none" else SleepText.duration(it.duration)}"
        }
        return "Heart rate zones, ${SleepText.duration(breakdown.total)} in total. ${parts.replaceFirstChar(Char::uppercase)}."
    }
}
