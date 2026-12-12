package dev.baker272.vitals.domain.insights

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.ReadingCadence
import dev.baker272.vitals.core.model.TypicalRangePolicy
import dev.baker272.vitals.domain.insights.Fixtures.DAILY_METRIC
import dev.baker272.vitals.domain.insights.Fixtures.DAILY_POLICY
import dev.baker272.vitals.domain.insights.Fixtures.OCCASIONAL_METRIC
import dev.baker272.vitals.domain.insights.Fixtures.START
import dev.baker272.vitals.domain.insights.Fixtures.STEADY_28
import dev.baker272.vitals.domain.insights.Fixtures.descriptor
import dev.baker272.vitals.domain.insights.Fixtures.lastDay
import dev.baker272.vitals.domain.insights.Fixtures.series
import java.time.LocalDate
import java.time.YearMonth
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class InsightRulesTest {
    private val steps = descriptor(MetricId.STEPS, AggregationKind.SUM, DAILY_POLICY)
    private val noRange = descriptor(MetricId.HEART_RATE, AggregationKind.RANGE, TypicalRangePolicy.None)

    private fun daily(values: List<Double?>) = MetricInput(DAILY_METRIC, series(values))

    private fun stepsInput(values: List<Double?>) = MetricInput(steps, series(values, MetricId.STEPS))

    /** Weekly readings for the occasional metric, one every [every] days, starting on [START]. */
    private fun weekly(readings: List<Double>, every: Int = 7): MetricInput {
        val values = readings.flatMap { listOf(it) + List(every - 1) { null } }.dropLast(every - 1)
        return MetricInput(OCCASIONAL_METRIC, series(values, MetricId.WEIGHT))
    }

    private fun evaluate(rule: InsightRule, input: MetricInput, weekEnd: LocalDate = lastDay(input.series.days.map { null })) =
        rule.evaluate(input, weekEnd)

    @Test
    fun `drift days counts calendar days from the start of the drift`() {
        val insight = evaluate(InsightRules.DriftDays, daily(STEADY_28 + listOf(120.0, 120.0, null, 120.0)))!!
        assertThat(insight.ruleId).isEqualTo("drift-days")
        assertThat(insight.values["side"]).isEqualTo(InsightValue.Side(DriftDirection.ABOVE))
        assertThat(insight.values["days"]).isEqualTo(InsightValue.Count(4))
        assertThat(insight.values["readings"]).isEqualTo(InsightValue.Count(3))
        assertThat(insight.values["usualHigh"]).isEqualTo(InsightValue.Quantity(110.0))
        assertThat(insight.baselines).hasSize(1)
    }

    @Test
    fun `drift days is silent when steady, for occasional metrics and without a range`() {
        assertThat(evaluate(InsightRules.DriftDays, daily(STEADY_28 + 105.0))).isNull()
        assertThat(evaluate(InsightRules.DriftDays, weekly(List(8) { 80.0 } + listOf(90.0, 90.0)))).isNull()
        assertThat(evaluate(InsightRules.DriftDays, MetricInput(noRange, series(STEADY_28, MetricId.HEART_RATE)))).isNull()
    }

    @Test
    fun `drift readings reports occasional metrics only`() {
        val input = weekly(List(8) { if (it % 2 == 0) 80.0 else 82.0 } + listOf(70.0, 70.0))
        val insight = evaluate(InsightRules.DriftReadings, input)!!
        assertThat(insight.values["side"]).isEqualTo(InsightValue.Side(DriftDirection.BELOW))
        assertThat(insight.values["readings"]).isEqualTo(InsightValue.Count(2))
        assertThat(evaluate(InsightRules.DriftReadings, daily(STEADY_28 + List(3) { 120.0 }))).isNull()
    }

    /** 181 days: 100 until day 120, then [later]. The rule compares days 62..89 with days 153..180. */
    private fun creep(later: Double, halfWidth: Double = 2.0, gapBefore: Int = 0): MetricInput {
        val policy = TypicalRangePolicy.PersonalBaseline(28, 14, minimumHalfWidth = halfWidth)
        val values = List(181) { day ->
            if (day < gapBefore) {
                null
            } else if (day < 120) {
                100.0
            } else {
                later
            }
        }
        return MetricInput(descriptor(MetricId.RESTING_HEART_RATE, AggregationKind.LATEST, policy), series(values))
    }

    private val creepWeekEnd = START.plusDays(180)

    @Test
    fun `long term change reports slow creep the rolling range absorbs`() {
        val insight = InsightRules.LongTermChange.evaluate(creep(later = 106.0), creepWeekEnd)!!
        assertThat(insight.values["trend"]).isEqualTo(InsightValue.Trend(up = true))
        assertThat(insight.values["change"]).isEqualTo(InsightValue.Change(6.0))
        // The earlier window is 4 to 31 March and the comparison day is 1 April: the month comes from the window's
        // midpoint, 18 March, so the sentence names the month the old level was measured in.
        assertThat(insight.baselines.first().windowEnd).isEqualTo(LocalDate.of(2030, 3, 31))
        assertThat(insight.values["month"]).isEqualTo(InsightValue.Month(YearMonth.of(2030, 3)))
        assertThat(insight.values["threshold"]).isEqualTo(InsightValue.Change(4.0))
        assertThat(insight.baselines.map { it.median }).containsExactly(100.0, 106.0).inOrder()

        // The badge has long since accepted the new level.
        assertThat(DriftClassifier.classify(creep(106.0).series, creep(106.0).descriptor, creepWeekEnd))
            .isInstanceOf(DriftState.Steady::class.java)
    }

    @Test
    fun `long term change reports downward creep`() {
        val insight = InsightRules.LongTermChange.evaluate(creep(later = 94.0), creepWeekEnd)!!
        assertThat(insight.values["trend"]).isEqualTo(InsightValue.Trend(up = false))
        assertThat(insight.values["change"]).isEqualTo(InsightValue.Change(6.0))
    }

    @Test
    fun `long term change stays quiet below the threshold or without history`() {
        assertThat(InsightRules.LongTermChange.evaluate(creep(later = 103.0), creepWeekEnd)).isNull()
        assertThat(InsightRules.LongTermChange.evaluate(creep(later = 106.0, halfWidth = 0.0), creepWeekEnd)).isNull()
        // Nothing recorded three months ago.
        assertThat(InsightRules.LongTermChange.evaluate(creep(later = 106.0, gapBefore = 100), creepWeekEnd)).isNull()
        // Nothing recorded recently.
        assertThat(InsightRules.LongTermChange.evaluate(creep(later = 106.0), START.plusDays(400))).isNull()
        assertThat(InsightRules.LongTermChange.evaluate(MetricInput(noRange, series(STEADY_28, MetricId.HEART_RATE)), creepWeekEnd))
            .isNull()
    }

    @Test
    fun `long term change needs its own minimum sample size`() {
        // Occasional metric: 4 readings satisfy the baseline but not the rule's 8.
        val policy = TypicalRangePolicy.PersonalBaseline(56, 4, minimumHalfWidth = 0.5, cadence = ReadingCadence.OCCASIONAL)
        val sparse = List(200) { day -> if (day % 14 == 0) (if (day < 120) 80.0 else 85.0) else null }
        val input = MetricInput(descriptor(MetricId.WEIGHT, AggregationKind.LATEST, policy), series(sparse, MetricId.WEIGHT))
        assertThat(InsightRules.LongTermChange.evaluate(input, START.plusDays(195))).isNull()

        val dense = List(200) { day -> if (day % 7 == 0) (if (day < 120) 80.0 else 85.0) else null }
        val denseInput = MetricInput(input.descriptor, series(dense, MetricId.WEIGHT))
        assertThat(InsightRules.LongTermChange.evaluate(denseInput, START.plusDays(195))).isNotNull()
    }

    @Test
    fun `week rules split totals from levels`() {
        val week = List(7) { 105.0 }
        val total = evaluate(InsightRules.WeekDailyTotal, stepsInput(STEADY_28 + week))!!
        assertThat(total.values["average"]).isEqualTo(InsightValue.Quantity(105.0))
        assertThat(total.values["days"]).isEqualTo(InsightValue.Count(7))
        assertThat(total.values["low"]).isEqualTo(InsightValue.Quantity(100.0))
        assertThat(total.values["high"]).isEqualTo(InsightValue.Quantity(110.0))
        assertThat(total.baselines.single().windowEnd).isEqualTo(START.plusDays(27))
        assertThat(evaluate(InsightRules.WeekAverage, stepsInput(STEADY_28 + week))).isNull()

        assertThat(evaluate(InsightRules.WeekAverage, daily(STEADY_28 + week))).isNotNull()
        assertThat(evaluate(InsightRules.WeekDailyTotal, daily(STEADY_28 + week))).isNull()
    }

    @Test
    fun `week rules need four days with data and a baseline`() {
        val sparseWeek = listOf(105.0, null, 105.0, null, 105.0, null, null)
        assertThat(evaluate(InsightRules.WeekAverage, daily(STEADY_28 + sparseWeek))).isNull()
        val fourDays = listOf(105.0, null, 105.0, null, 105.0, null, 105.0)
        assertThat(evaluate(InsightRules.WeekAverage, daily(STEADY_28 + fourDays))!!.values["days"]).isEqualTo(InsightValue.Count(4))
        // Only a week of history, so no usual range before it.
        assertThat(evaluate(InsightRules.WeekAverage, daily(List(7) { 105.0 }))).isNull()
        assertThat(evaluate(InsightRules.WeekAverage, weekly(List(10) { 80.0 }, every = 1))).isNull()
        assertThat(evaluate(InsightRules.WeekAverage, MetricInput(noRange, series(STEADY_28, MetricId.HEART_RATE)))).isNull()
    }

    @Test
    fun `summary runs rules in order across metrics`() {
        val inputs = listOf(daily(STEADY_28 + List(7) { 120.0 }), stepsInput(STEADY_28 + List(7) { 105.0 }))
        val summary = WeeklySummaryBuilder().build(inputs, START.plusDays(34))
        assertThat(summary.weekStart).isEqualTo(START.plusDays(28))
        assertThat(summary.insights.map { it.ruleId to it.metric })
            .containsExactly(
                "drift-days" to MetricId.RESTING_HEART_RATE,
                "week-daily-total" to MetricId.STEPS,
                "week-average" to MetricId.RESTING_HEART_RATE
            ).inOrder()
    }

    @Test
    fun `rule ids are unique and inputs must match`() {
        assertThrows(IllegalArgumentException::class.java) { WeeklySummaryBuilder(listOf(InsightRules.DriftDays, InsightRules.DriftDays)) }
        assertThrows(IllegalArgumentException::class.java) { MetricInput(steps, series(STEADY_28)) }
    }
}
