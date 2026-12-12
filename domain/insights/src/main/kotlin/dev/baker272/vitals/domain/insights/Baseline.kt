package dev.baker272.vitals.domain.insights

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.TypicalRangePolicy
import java.time.LocalDate
import kotlin.math.floor

/**
 * The owner's usual level for one metric, computed from the days just before a given day.
 *
 * Every field is shown in the "?" bubble so the number can be traced back to its inputs.
 *
 * @property windowStart first local day of the window, inclusive.
 * @property windowEnd last local day of the window, inclusive. The day being judged is never part of its own baseline.
 * @property sampleDays days in the window that had a reading.
 * @property median middle value of those days, in internal units.
 * @property low bottom of the usual range: the 10th percentile, or lower when widened to the policy minimum.
 * @property high top of the usual range: the 90th percentile, or higher when widened to the policy minimum.
 * @property widenedToMinimum true when either edge was moved out to the policy's minimum half width.
 */
data class Baseline(
    val metric: MetricId,
    val windowStart: LocalDate,
    val windowEnd: LocalDate,
    val sampleDays: Int,
    val median: Double,
    val low: Double,
    val high: Double,
    val widenedToMinimum: Boolean
) {
    /** Whether [value] sits inside the usual range, edges included. */
    operator fun contains(value: Double): Boolean = value in low..high
}

/** Outcome of a baseline computation. */
sealed interface BaselineResult {
    /** Enough days had data. */
    data class Available(val baseline: Baseline) : BaselineResult

    /** Too few days had data. The UI can say how many more are needed. */
    data class NotEnoughData(val sampleDays: Int, val requiredDays: Int) : BaselineResult
}

/**
 * Computes personal baselines.
 *
 * The usual range is the middle 80% of the window's daily values (10th to 90th percentile, linear interpolation),
 * widened symmetrically about the median when it is narrower than [TypicalRangePolicy.PersonalBaseline.minimumHalfWidth]
 * on either side. Percentiles are used rather than a mean and standard deviation because one unusual day, such as a
 * long hike, should not stretch the range.
 */
object BaselineCalculator {
    /** Lower percentile of the usual range. */
    const val LOW_PERCENTILE = 0.10

    /** Upper percentile of the usual range. */
    const val HIGH_PERCENTILE = 0.90

    private const val MEDIAN_PERCENTILE = 0.5

    /**
     * Baseline for judging [day]: built from the [TypicalRangePolicy.PersonalBaseline.windowDays] local days before it.
     * Days outside [series] count as missing.
     */
    fun baselineFor(series: DailySeries, policy: TypicalRangePolicy.PersonalBaseline, day: LocalDate): BaselineResult {
        val windowStart = day.minusDays(policy.windowDays.toLong())
        val windowEnd = day.minusDays(1)
        val values =
            series.days
                .asSequence()
                .filter { it.date in windowStart..windowEnd }
                .filterIsInstance<DailyValue.Present>()
                .map { it.value }
                .sorted()
                .toList()
        if (values.size < policy.minimumDays) {
            return BaselineResult.NotEnoughData(sampleDays = values.size, requiredDays = policy.minimumDays)
        }
        val median = percentile(values, MEDIAN_PERCENTILE)
        val p10 = percentile(values, LOW_PERCENTILE)
        val p90 = percentile(values, HIGH_PERCENTILE)
        val low = minOf(p10, median - policy.minimumHalfWidth)
        val high = maxOf(p90, median + policy.minimumHalfWidth)
        return BaselineResult.Available(
            Baseline(
                metric = series.metric,
                windowStart = windowStart,
                windowEnd = windowEnd,
                sampleDays = values.size,
                median = median,
                low = low,
                high = high,
                widenedToMinimum = low < p10 || high > p90
            )
        )
    }

    /**
     * Percentile [p] in 0..1 of ascending, non-empty [sorted], interpolating linearly between closest ranks
     * (the method used by most spreadsheet PERCENTILE functions).
     */
    internal fun percentile(sorted: List<Double>, p: Double): Double {
        require(sorted.isNotEmpty()) { "sorted must not be empty" }
        require(p in 0.0..1.0) { "p must be within 0..1" }
        val rank = (sorted.size - 1) * p
        val lower = floor(rank).toInt()
        val upper = minOf(lower + 1, sorted.lastIndex)
        return sorted[lower] + (rank - lower) * (sorted[upper] - sorted[lower])
    }
}
