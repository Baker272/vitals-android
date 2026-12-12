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
import dev.baker272.vitals.domain.insights.Fixtures.dayAfter
import dev.baker272.vitals.domain.insights.Fixtures.descriptor
import dev.baker272.vitals.domain.insights.Fixtures.lastDay
import dev.baker272.vitals.domain.insights.Fixtures.series
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class DriftClassifierTest {
    private val high = 120.0
    private val low = 90.0
    private val inside = 105.0

    /** The first day after the 28 steady days, where every scenario's test readings start. */
    private val firstTestDay = dayAfter(STEADY_28)

    private fun classify(
        values: List<Double?>,
        start: LocalDate = START,
        asOf: LocalDate = lastDay(values, start),
        policy: DriftPolicy? = null
    ) = DriftClassifier.classify(series(values, start = start), DAILY_METRIC, asOf, policy)

    private fun drifting(state: DriftState): DriftState.Drifting {
        assertThat(state).isInstanceOf(DriftState.Drifting::class.java)
        return state as DriftState.Drifting
    }

    @Test
    fun `metric without a typical range has no drift`() {
        val heartRate = descriptor(MetricId.HEART_RATE, AggregationKind.RANGE, TypicalRangePolicy.None)
        val state = DriftClassifier.classify(series(STEADY_28, metric = MetricId.HEART_RATE), heartRate, lastDay(STEADY_28))
        assertThat(state).isEqualTo(DriftState.NoTypicalRange)
    }

    @Test
    fun `series and descriptor must match`() {
        assertThrows(IllegalArgumentException::class.java) {
            DriftClassifier.classify(series(STEADY_28, metric = MetricId.STEPS), DAILY_METRIC, lastDay(STEADY_28))
        }
    }

    @Test
    fun `no readings at all needs more history`() {
        val values = List(10) { null }
        assertThat(classify(values)).isEqualTo(DriftState.NotEnoughHistory(sampleDays = 0, requiredDays = 14))
        assertThat(classify(STEADY_28, asOf = START.minusDays(1))).isEqualTo(DriftState.NotEnoughHistory(0, 14))
    }

    @Test
    fun `too few days before the last reading needs more history`() {
        assertThat(classify(List(10) { 100.0 })).isEqualTo(DriftState.NotEnoughHistory(sampleDays = 9, requiredDays = 14))
    }

    @Test
    fun `readings inside the range are steady`() {
        val state = classify(STEADY_28 + inside)
        assertThat(state).isInstanceOf(DriftState.Steady::class.java)
        state as DriftState.Steady
        assertThat(state.lastReading).isEqualTo(firstTestDay)
        assertThat(state.lastValue).isEqualTo(inside)
        assertThat(state.baseline.low).isEqualTo(100.0)
        assertThat(state.baseline.high).isEqualTo(110.0)
    }

    @Test
    fun `a reading exactly on the edge is inside`() {
        assertThat(classify(STEADY_28 + List(3) { 110.0 })).isInstanceOf(DriftState.Steady::class.java)
    }

    @Test
    fun `one or two unusual days do not flip the badge`() {
        assertThat(classify(STEADY_28 + high)).isInstanceOf(DriftState.Steady::class.java)
        assertThat(classify(STEADY_28 + List(2) { high })).isInstanceOf(DriftState.Steady::class.java)
    }

    @Test
    fun `three days above reports drift from the first of them`() {
        val state = drifting(classify(STEADY_28 + List(3) { high }))
        assertThat(state.direction).isEqualTo(DriftDirection.ABOVE)
        assertThat(state.since).isEqualTo(firstTestDay)
        assertThat(state.readingsInDirection).isEqualTo(3)
        assertThat(state.lastReading).isEqualTo(firstTestDay.plusDays(2))
    }

    @Test
    fun `three days below reports drift below`() {
        val state = drifting(classify(STEADY_28 + List(3) { low }))
        assertThat(state.direction).isEqualTo(DriftDirection.BELOW)
        assertThat(state.since).isEqualTo(firstTestDay)
    }

    @Test
    fun `drift clears only after two days back inside`() {
        val values = STEADY_28 + listOf(high, high, high, inside, high, inside, inside)

        // One day back inside keeps the drift and does not count toward it.
        val afterOneInside = drifting(classify(values, asOf = firstTestDay.plusDays(3)))
        assertThat(afterOneInside.readingsInDirection).isEqualTo(3)

        // Another day above resets the count of days inside and adds to the drift.
        val afterHighAgain = drifting(classify(values, asOf = firstTestDay.plusDays(4)))
        assertThat(afterHighAgain.readingsInDirection).isEqualTo(4)
        assertThat(afterHighAgain.since).isEqualTo(firstTestDay)

        assertThat(classify(values, asOf = firstTestDay.plusDays(5))).isInstanceOf(DriftState.Drifting::class.java)
        assertThat(classify(values)).isInstanceOf(DriftState.Steady::class.java)
    }

    @Test
    fun `swinging from above to below clears first, then reports below`() {
        val values = STEADY_28 + listOf(high, high, high, low, low, low)
        assertThat(classify(values, asOf = firstTestDay.plusDays(4))).isInstanceOf(DriftState.Steady::class.java)
        val state = drifting(classify(values))
        assertThat(state.direction).isEqualTo(DriftDirection.BELOW)
        assertThat(state.since).isEqualTo(firstTestDay.plusDays(3))
        assertThat(state.readingsInDirection).isEqualTo(3)
    }

    @Test
    fun `with a slow exit, the other side can take over directly`() {
        val policy = DriftPolicy(enterAfterReadings = 2, exitAfterReadings = 3, maxGapDays = 2)
        val values = STEADY_28 + listOf(high, high, low, low)
        assertThat(drifting(classify(values, asOf = firstTestDay.plusDays(2), policy = policy)).direction)
            .isEqualTo(DriftDirection.ABOVE)
        val state = drifting(classify(values, policy = policy))
        assertThat(state.direction).isEqualTo(DriftDirection.BELOW)
        assertThat(state.since).isEqualTo(firstTestDay.plusDays(2))
        assertThat(state.readingsInDirection).isEqualTo(2)
    }

    @Test
    fun `a lasting drift is judged against the range from before it began`() {
        // Without freezing, 120 would reach the 90th percentile of a rolling window within a few days.
        val state = drifting(classify(STEADY_28 + List(14) { high }))
        assertThat(state.since).isEqualTo(firstTestDay)
        assertThat(state.readingsInDirection).isEqualTo(14)
        assertThat(state.baseline.windowEnd).isEqualTo(firstTestDay.minusDays(1))
        assertThat(state.baseline.high).isEqualTo(110.0)
    }

    @Test
    fun `a drift that lasts a full window becomes the new usual range`() {
        val values = STEADY_28 + List(30) { high }
        assertThat(classify(values, asOf = firstTestDay.plusDays(27))).isInstanceOf(DriftState.Drifting::class.java)
        val state = classify(values)
        assertThat(state).isInstanceOf(DriftState.Steady::class.java)
        state as DriftState.Steady
        assertThat(state.baseline.median).isEqualTo(high)
    }

    @Test
    fun `a gap of up to two days keeps the run going`() {
        val state = drifting(classify(STEADY_28 + listOf(high, high, null, null, high)))
        assertThat(state.since).isEqualTo(firstTestDay)
        assertThat(state.readingsInDirection).isEqualTo(3)
    }

    @Test
    fun `a longer gap starts over`() {
        assertThat(classify(STEADY_28 + listOf(high, high, null, null, null, high))).isInstanceOf(DriftState.Steady::class.java)
    }

    @Test
    fun `a stale last reading says nothing about now`() {
        val last = lastDay(STEADY_28)
        assertThat(classify(STEADY_28, asOf = last.plusDays(2))).isInstanceOf(DriftState.Steady::class.java)
        assertThat(classify(STEADY_28, asOf = last.plusDays(3))).isEqualTo(DriftState.NoRecentData(last))
    }

    @Test
    fun `days after asOf are ignored`() {
        val values = STEADY_28 + List(3) { high }
        assertThat(classify(values, asOf = firstTestDay.plusDays(1))).isInstanceOf(DriftState.Steady::class.java)
    }

    @Test
    fun `local days carry across daylight saving changes`() {
        // 2030-03-10 and 2030-11-03 are clock change days in much of North America. Days are local dates, so the
        // 23 or 25 hour day is still exactly one day and the drift starts on it.
        for (changeDay in listOf(LocalDate.of(2030, 3, 10), LocalDate.of(2030, 11, 3))) {
            val start = changeDay.minusDays(28)
            val state = drifting(classify(STEADY_28 + List(3) { high }, start = start))
            assertThat(state.since).isEqualTo(changeDay)
            assertThat(state.baseline.windowEnd).isEqualTo(changeDay.plusDays(1))
        }
    }

    @Test
    fun `occasional readings tolerate week long gaps`() {
        // Eight weekly readings alternating 80 and 82, then two at 90, then one back at 81.
        val weekly = List(8) { if (it % 2 == 0) 80.0 else 82.0 } + listOf(90.0, 90.0, 81.0)
        val values = weekly.flatMap { listOf(it) + List(6) { null } }.dropLast(6)
        fun at(week: Int) = DriftClassifier.classify(series(values, MetricId.WEIGHT), OCCASIONAL_METRIC, START.plusDays(7L * week))

        assertThat(at(2)).isEqualTo(DriftState.NotEnoughHistory(sampleDays = 2, requiredDays = 4))
        assertThat(at(8)).isInstanceOf(DriftState.Steady::class.java)
        val state = drifting(at(9))
        assertThat(state.since).isEqualTo(START.plusDays(56))
        assertThat(state.readingsInDirection).isEqualTo(2)
        assertThat(at(10)).isInstanceOf(DriftState.Steady::class.java)
    }

    @Test
    fun `totals are judged up to yesterday, everything else up to today`() {
        val today = LocalDate.of(2030, 6, 1)
        val steps = descriptor(MetricId.STEPS, AggregationKind.SUM, DAILY_POLICY)
        assertThat(DriftClassifier.lastCompleteDay(steps, today)).isEqualTo(today.minusDays(1))
        assertThat(DriftClassifier.lastCompleteDay(DAILY_METRIC, today)).isEqualTo(today)
    }

    @Test
    fun `policy defaults follow cadence and reject nonsense`() {
        assertThat(DriftPolicy.forCadence(ReadingCadence.DAILY)).isEqualTo(DriftPolicy.DAILY)
        assertThat(DriftPolicy.forCadence(ReadingCadence.OCCASIONAL)).isEqualTo(DriftPolicy.OCCASIONAL)
        assertThrows(IllegalArgumentException::class.java) { DriftPolicy(0, 1, 0) }
        assertThrows(IllegalArgumentException::class.java) { DriftPolicy(1, 0, 0) }
        assertThrows(IllegalArgumentException::class.java) { DriftPolicy(1, 1, -1) }
    }
}
