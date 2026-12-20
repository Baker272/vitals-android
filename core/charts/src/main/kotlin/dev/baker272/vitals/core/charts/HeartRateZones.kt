package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.HeartRateBand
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
data class ZoneSlice(
    val number: Int,
    val lowBpm: Int,
    val highBpm: Int?,
    val duration: Duration,
    /** Replaces "Zone n" for bands that are not zones, such as "Below zone 1" or "60 to 79 bpm". */
    val name: String? = null
) {
    /** "Zone 3", or [name] when set. */
    val label: String get() = name ?: "Zone $number"

    /** "130 to 149 bpm", or "170 bpm and up" for the top zone. Empty when [name] already holds the range. */
    val rangeText: String
        get() = when {
            name != null && lowBpm < 0 -> ""
            highBpm == null -> "$lowBpm bpm and up"
            else -> "$lowBpm to ${highBpm - 1} bpm"
        }

    /** Label and range as one line, for example "Zone 3, 130 to 149 bpm". */
    val line: String get() = if (rangeText.isEmpty()) label else "$label, $rangeText"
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
         * Turns [bands] from `HeartRateBands.split` into slices. Zone bands keep their number, time below zone 1 is shown only
         * when there is some, and plain bands are named by their bpm range with empty bands at either end dropped.
         */
        fun fromBands(bands: List<HeartRateBand>): ZoneBreakdown {
            val zoned = bands.any { it.zone != null }
            val kept = if (zoned) {
                bands.filter { it.zone != null || !it.time.isZero }
            } else {
                val first = bands.indexOfFirst { !it.time.isZero }
                val last = bands.indexOfLast { !it.time.isZero }
                if (first < 0) emptyList() else bands.subList(first, last + 1)
            }
            return ZoneBreakdown(
                kept.mapIndexed { i, band ->
                    val low = band.lowBpm
                    val high = band.highBpm
                    val zone = band.zone
                    when {
                        zone != null -> ZoneSlice(zone, low ?: 0, high, band.time)
                        zoned -> ZoneSlice(0, NO_LOW, high, band.time, "Below zone 1, under $high bpm")
                        else -> ZoneSlice(i + 1, NO_LOW, high, band.time, plainName(low, high))
                    }
                }
            )
        }

        private const val NO_LOW = -1

        private fun plainName(low: Int?, high: Int?): String = when {
            low == null -> "Under $high bpm"
            high == null -> "$low bpm and up"
            else -> "$low to ${high - 1} bpm"
        }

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
            "${it.name ?: "zone ${it.number}"} ${if (it.duration.isZero) "none" else SleepText.duration(it.duration)}"
        }
        return "Heart rate zones, ${SleepText.duration(breakdown.total)} in total. ${parts.replaceFirstChar(Char::uppercase)}."
    }
}
