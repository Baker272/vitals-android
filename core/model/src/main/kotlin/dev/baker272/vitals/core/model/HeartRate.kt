package dev.baker272.vitals.core.model

import java.time.Duration

/** Mean heart rate in one 10 second step of a workout, [offset] from the workout start. Steps with no reading are absent. */
data class WorkoutHeartRatePoint(val offset: Duration, val bpm: Double)

/** Time spent in one 5 bpm bucket on one day. [lowBpm] is the bucket's lower bound. */
data class HeartRateBucket(val lowBpm: Int, val seconds: Long)

/**
 * Time spent in one heart rate band on one day.
 *
 * @property lowBpm inclusive lower bound, or null for the lowest band.
 * @property highBpm exclusive upper bound, or null for the highest band.
 * @property zone 1 to 5 when bands are zones of a max heart rate the owner set; null for plain bpm bands and for the time
 *   below zone 1.
 */
data class HeartRateBand(val lowBpm: Int?, val highBpm: Int?, val zone: Int?, val time: Duration)

/**
 * Splits a day's [HeartRateBucket]s into bands. With a max heart rate the owner set, bands are Zone 1 to Zone 5 at 50, 60, 70, 80
 * and 90 percent of it, plus the time below Zone 1. Without one, bands are plain 20 bpm steps. There is no age formula.
 * A bucket is placed by its midpoint.
 */
object HeartRateBands {
    /** Zone lower bounds as percent of max heart rate, Zone 1 first. */
    val ZONE_PERCENTS: List<Int> = listOf(50, 60, 70, 80, 90)

    /** Plain band edges in bpm, used until the owner sets a max heart rate. */
    val PLAIN_EDGES: List<Int> = listOf(60, 80, 100, 120, 140, 160, 180)

    private const val BUCKET_MIDPOINT = 2.5
    private const val PERCENT = 100.0

    /** Bands for [buckets]: zones when [maxHeartRate] is set and positive, plain bpm bands otherwise. Empty bands are kept. */
    fun split(buckets: List<HeartRateBucket>, maxHeartRate: Double?): List<HeartRateBand> {
        val zoned = maxHeartRate != null && maxHeartRate > 0
        val edges = if (zoned) ZONE_PERCENTS.map { Math.round(maxHeartRate * it / PERCENT).toInt() } else PLAIN_EDGES
        val seconds = LongArray(edges.size + 1)
        for (bucket in buckets) {
            val mid = bucket.lowBpm + BUCKET_MIDPOINT
            seconds[edges.count { mid >= it }] += bucket.seconds
        }
        return seconds.indices.map { index ->
            HeartRateBand(
                lowBpm = edges.getOrNull(index - 1),
                highBpm = edges.getOrNull(index),
                zone = if (zoned && index > 0) index else null,
                time = Duration.ofSeconds(seconds[index])
            )
        }
    }
}
