package dev.baker272.vitals.data.repository.sync

import dev.baker272.vitals.core.database.entity.DailyHeartRateHistogramEntity
import dev.baker272.vitals.core.database.entity.WorkoutHeartRateSampleEntity
import dev.baker272.vitals.core.model.Measurement
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** A workout's row id and time span, enough to cut its heart rate bins out of a series. */
internal data class WorkoutSpan(val id: String, val start: Instant, val end: Instant)

/**
 * Turns a raw heart rate series into the two bounded shapes schema 3 caches: seconds per 5 bpm bucket per local day, and
 * 10 second bins inside workouts. The raw series itself is never stored. Pure functions; never logs.
 */
internal object HeartRateDetail {
    /** Width of one histogram bucket in bpm. */
    const val BUCKET_WIDTH = 5

    /** Lower bound of the lowest bucket. Slower readings are counted here. */
    const val LOWEST_BUCKET = 30

    /** Lower bound of the highest bucket. Faster readings are counted here. */
    const val HIGHEST_BUCKET = 225

    /** Width of one workout bin in seconds. */
    const val BIN_SECONDS = 10

    /** Longest time one sample may stand for, so a watch gap never adds time in a bucket. */
    val MAX_SAMPLE_WEIGHT: Duration = Duration.ofSeconds(60)

    /** Bucket lower bound for [bpm], clamped into `[LOWEST_BUCKET, HIGHEST_BUCKET]`. */
    fun bucketOf(bpm: Double): Int = ((Math.floorDiv(bpm.toInt(), BUCKET_WIDTH)) * BUCKET_WIDTH).coerceIn(LOWEST_BUCKET, HIGHEST_BUCKET)

    /**
     * Seconds per bucket per local day for [days], from [samples] of any order. Each sample stands for the time until the next
     * sample, at most [MAX_SAMPLE_WEIGHT]; the last sample stands for [MAX_SAMPLE_WEIGHT]. A sample's day is its own local day.
     * Samples with no usable value are skipped.
     */
    fun dailyHistogram(source: String, samples: List<Measurement>, days: ClosedRange<LocalDate>): List<DailyHeartRateHistogramEntity> {
        val sorted = samples.filter { it.value.isFinite() && it.value > 0 }.sortedBy { it.start.instant }
        val seconds = mutableMapOf<Pair<LocalDate, Int>, Long>()
        sorted.forEachIndexed { index, sample ->
            val day = sample.start.localDate
            if (day !in days) return@forEachIndexed
            val next = sorted.getOrNull(index + 1)?.start?.instant
            val weight = next?.let { minOf(Duration.between(sample.start.instant, it), MAX_SAMPLE_WEIGHT) } ?: MAX_SAMPLE_WEIGHT
            if (weight.isZero) return@forEachIndexed
            val key = day to bucketOf(sample.value)
            seconds[key] = (seconds[key] ?: 0L) + weight.seconds
        }
        return seconds.map { (key, total) -> DailyHeartRateHistogramEntity(source, key.first.toEpochDay(), key.second, total) }
    }

    /** Mean bpm per 10 second bin of each workout, from the samples that start inside it. Empty bins are left out. */
    fun workoutBins(workouts: List<WorkoutSpan>, samples: List<Measurement>): List<WorkoutHeartRateSampleEntity> {
        val usable = samples.filter { it.value.isFinite() && it.value > 0 }
        return workouts.flatMap { workout ->
            usable
                .filter { !it.start.instant.isBefore(workout.start) && it.start.instant.isBefore(workout.end) }
                .groupBy { Duration.between(workout.start, it.start.instant).seconds.toInt() / BIN_SECONDS * BIN_SECONDS }
                .map { (offset, inBin) -> WorkoutHeartRateSampleEntity(workout.id, offset, inBin.map { it.value }.average()) }
                .sortedBy { it.offsetSeconds }
        }
    }
}
