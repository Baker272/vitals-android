package dev.baker272.vitals.domain.insights

import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.ReadingCadence
import dev.baker272.vitals.core.model.TypicalRangePolicy
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** The v0.3 weekly summary rules. Ids are stable and shown in the "?" bubble. */
object InsightRules {
    /** Every rule, in the order a summary lists them: ongoing drift first, then long-term change, then the week itself. */
    val ALL: List<InsightRule> = listOf(DriftDays, DriftReadings, LongTermChange, WeekDailyTotal, WeekAverage)

    private fun baselinePolicy(input: MetricInput) = input.descriptor.typicalRange as? TypicalRangePolicy.PersonalBaseline

    private fun available(result: BaselineResult): Baseline? = (result as? BaselineResult.Available)?.baseline

    private fun usualRange(baseline: Baseline) = mapOf(
        "usualLow" to InsightValue.Quantity(baseline.low),
        "usualMedian" to InsightValue.Quantity(baseline.median),
        "usualHigh" to InsightValue.Quantity(baseline.high)
    )

    /** The drift state as of [weekEnd] when it is a drift for a metric of [cadence], otherwise null. */
    private fun driftFor(input: MetricInput, weekEnd: LocalDate, cadence: ReadingCadence): DriftState.Drifting? {
        if (baselinePolicy(input)?.cadence != cadence) return null
        return DriftClassifier.classify(input.series, input.descriptor, weekEnd) as? DriftState.Drifting
    }

    /** An ongoing drift in a metric read most days, counted in days. */
    object DriftDays : InsightRule {
        override val id = "drift-days"
        override val template = "Your {metric} has been {side} your usual range for {days} days."
        override val minimumSamples = DriftPolicy.DAILY.enterAfterReadings

        override fun evaluate(input: MetricInput, weekEnd: LocalDate): Insight? {
            val drift = driftFor(input, weekEnd, ReadingCadence.DAILY) ?: return null
            val days = ChronoUnit.DAYS.between(drift.since, drift.lastReading).toInt() + 1
            return Insight(
                ruleId = id,
                metric = input.descriptor.id,
                values =
                    mapOf(
                        "side" to InsightValue.Side(drift.direction),
                        "days" to InsightValue.Count(days),
                        "readings" to InsightValue.Count(drift.readingsInDirection),
                        "latest" to InsightValue.Quantity(drift.lastValue)
                    ) + usualRange(drift.baseline),
                baselines = listOf(drift.baseline)
            )
        }
    }

    /** An ongoing drift in an occasional metric such as weight, counted in readings. */
    object DriftReadings : InsightRule {
        override val id = "drift-readings"
        override val template = "Your last {readings} {metric} readings have been {side} your usual range."
        override val minimumSamples = DriftPolicy.OCCASIONAL.enterAfterReadings

        override fun evaluate(input: MetricInput, weekEnd: LocalDate): Insight? {
            val drift = driftFor(input, weekEnd, ReadingCadence.OCCASIONAL) ?: return null
            return Insight(
                ruleId = id,
                metric = input.descriptor.id,
                values =
                    mapOf(
                        "side" to InsightValue.Side(drift.direction),
                        "readings" to InsightValue.Count(drift.readingsInDirection),
                        "latest" to InsightValue.Quantity(drift.lastValue)
                    ) + usualRange(drift.baseline),
                baselines = listOf(drift.baseline)
            )
        }
    }

    /**
     * Slow change that a rolling baseline absorbs: the current baseline median against the one from
     * [LOOKBACK_DAYS] days earlier. The threshold is [THRESHOLD_MULTIPLE] times the metric's minimum half width, so
     * a metric with no minimum half width never reports here. `{month}` is the month of the earlier window's midpoint,
     * so it names the period the old level came from.
     */
    object LongTermChange : InsightRule {
        /** About three months, in whole weeks. */
        const val LOOKBACK_DAYS = 91L

        /** Change needed, as a multiple of [TypicalRangePolicy.PersonalBaseline.minimumHalfWidth]. */
        const val THRESHOLD_MULTIPLE = 2.0

        override val id = "long-term-change"
        override val template = "Your usual {metric} has moved {trend} about {change} since {month}."
        override val minimumSamples = 8

        override fun evaluate(input: MetricInput, weekEnd: LocalDate): Insight? {
            val policy = baselinePolicy(input)
            val nowDay = weekEnd.plusDays(1)
            val thenDay = nowDay.minusDays(LOOKBACK_DAYS)
            val now = policy?.let { available(BaselineCalculator.baselineFor(input.series, it, nowDay)) }
            val then = policy?.let { available(BaselineCalculator.baselineFor(input.series, it, thenDay)) }
            val threshold = (policy?.minimumHalfWidth ?: 0.0) * THRESHOLD_MULTIPLE
            val required = maxOf(minimumSamples, policy?.minimumDays ?: 0)
            val reportable =
                now != null && then != null && minOf(now.sampleDays, then.sampleDays) >= required &&
                    threshold > 0.0 && abs(now.median - then.median) >= threshold
            return if (!reportable) null else insight(input, then, now, thenDay.minusDays(policy.windowDays / 2L), threshold)
        }

        private fun insight(input: MetricInput, then: Baseline, now: Baseline, thenMidpoint: LocalDate, threshold: Double): Insight {
            val delta = now.median - then.median
            return Insight(
                ruleId = id,
                metric = input.descriptor.id,
                values =
                    mapOf(
                        "trend" to InsightValue.Trend(up = delta > 0),
                        "change" to InsightValue.Change(abs(delta)),
                        "month" to InsightValue.Month(YearMonth.from(thenMidpoint)),
                        "thenMedian" to InsightValue.Quantity(then.median),
                        "nowMedian" to InsightValue.Quantity(now.median),
                        "threshold" to InsightValue.Change(threshold)
                    ),
                baselines = listOf(then, now)
            )
        }
    }

    /** Shared logic for the two week rules: the week's mean against the usual range from the days before the week. */
    abstract class WeekRule internal constructor(private val totals: Boolean) : InsightRule {
        final override val minimumSamples = 4

        final override fun evaluate(input: MetricInput, weekEnd: LocalDate): Insight? {
            val policy = baselinePolicy(input)
            val applies =
                policy?.cadence == ReadingCadence.DAILY && (input.descriptor.aggregation == AggregationKind.SUM) == totals
            val weekStart = weekEnd.minusDays(WeeklySummaryBuilder.DAYS_IN_WEEK - 1L)
            val week =
                input.series.days
                    .filterIsInstance<DailyValue.Present>()
                    .filter { it.date in weekStart..weekEnd }
                    .map { it.value }
            val baseline =
                if (applies && week.size >= minimumSamples) {
                    available(BaselineCalculator.baselineFor(input.series, policy, weekStart))
                } else {
                    null
                }
            return baseline?.let {
                Insight(
                    ruleId = id,
                    metric = input.descriptor.id,
                    values =
                        mapOf(
                            "average" to InsightValue.Quantity(week.average()),
                            "days" to InsightValue.Count(week.size),
                            "low" to InsightValue.Quantity(it.low),
                            "high" to InsightValue.Quantity(it.high)
                        ),
                    baselines = listOf(it)
                )
            }
        }
    }

    /** The week's daily average of a total such as steps. */
    object WeekDailyTotal : WeekRule(totals = true) {
        override val id = "week-daily-total"
        override val template =
            "This week your {metric} averaged {average} a day, over {days} days with data. Your usual range is {low} to {high}."
    }

    /** The week's average of a level such as resting heart rate or sleep. */
    object WeekAverage : WeekRule(totals = false) {
        override val id = "week-average"
        override val template =
            "This week your {metric} averaged {average}, over {days} days with data. Your usual range is {low} to {high}."
    }
}
