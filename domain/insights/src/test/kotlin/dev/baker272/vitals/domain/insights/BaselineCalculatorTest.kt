package dev.baker272.vitals.domain.insights

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.TypicalRangePolicy
import dev.baker272.vitals.domain.insights.Fixtures.DAILY_POLICY
import dev.baker272.vitals.domain.insights.Fixtures.START
import dev.baker272.vitals.domain.insights.Fixtures.STEADY_28
import dev.baker272.vitals.domain.insights.Fixtures.dayAfter
import dev.baker272.vitals.domain.insights.Fixtures.series
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class BaselineCalculatorTest {
    private fun available(result: BaselineResult): Baseline {
        assertThat(result).isInstanceOf(BaselineResult.Available::class.java)
        return (result as BaselineResult.Available).baseline
    }

    @Test
    fun `percentile interpolates between closest ranks`() {
        val values = listOf(10.0, 20.0, 30.0, 40.0)
        assertThat(BaselineCalculator.percentile(values, 0.0)).isEqualTo(10.0)
        assertThat(BaselineCalculator.percentile(values, 1.0)).isEqualTo(40.0)
        assertThat(BaselineCalculator.percentile(values, 0.5)).isEqualTo(25.0)
        assertThat(BaselineCalculator.percentile(values, 0.1)).isWithin(1e-9).of(13.0)
        assertThat(BaselineCalculator.percentile(listOf(7.0), 0.9)).isEqualTo(7.0)
    }

    @Test
    fun `percentile rejects empty input and out of range p`() {
        assertThrows(IllegalArgumentException::class.java) { BaselineCalculator.percentile(emptyList(), 0.5) }
        assertThrows(IllegalArgumentException::class.java) { BaselineCalculator.percentile(listOf(1.0), 1.5) }
        assertThrows(IllegalArgumentException::class.java) { BaselineCalculator.percentile(listOf(1.0), -0.1) }
    }

    @Test
    fun `baseline uses the window before the judged day`() {
        val baseline = available(BaselineCalculator.baselineFor(series(STEADY_28), DAILY_POLICY, dayAfter(STEADY_28)))
        assertThat(baseline.windowStart).isEqualTo(START)
        assertThat(baseline.windowEnd).isEqualTo(START.plusDays(27))
        assertThat(baseline.sampleDays).isEqualTo(28)
        assertThat(baseline.median).isEqualTo(105.0)
        assertThat(baseline.low).isEqualTo(100.0)
        assertThat(baseline.high).isEqualTo(110.0)
        assertThat(baseline.widenedToMinimum).isFalse()
    }

    @Test
    fun `judged day and later days never enter the baseline`() {
        val values = STEADY_28 + listOf(500.0, 500.0)
        val baseline = available(BaselineCalculator.baselineFor(series(values), DAILY_POLICY, dayAfter(STEADY_28)))
        assertThat(baseline.high).isEqualTo(110.0)
    }

    @Test
    fun `days older than the window are excluded`() {
        // Day 0 is 29 days before the judged day, one day outside the 28 day window.
        val values = listOf(500.0) + STEADY_28
        val baseline = available(BaselineCalculator.baselineFor(series(values), DAILY_POLICY, dayAfter(values)))
        assertThat(baseline.sampleDays).isEqualTo(28)
        assertThat(baseline.high).isEqualTo(110.0)
    }

    @Test
    fun `too few days with data gives not enough data`() {
        val values = List(28) { if (it < 13) 100.0 else null }
        val result = BaselineCalculator.baselineFor(series(values), DAILY_POLICY, dayAfter(values))
        assertThat(result).isEqualTo(BaselineResult.NotEnoughData(sampleDays = 13, requiredDays = 14))
    }

    @Test
    fun `missing days are not zeros`() {
        val values = List(28) { if (it % 2 == 0) 100.0 else null }
        val baseline = available(BaselineCalculator.baselineFor(series(values), DAILY_POLICY, dayAfter(values)))
        assertThat(baseline.sampleDays).isEqualTo(14)
        assertThat(baseline.low).isEqualTo(100.0)
        assertThat(baseline.median).isEqualTo(100.0)
    }

    @Test
    fun `days before the series starts count as missing`() {
        val values = List(14) { 100.0 }
        val baseline = available(BaselineCalculator.baselineFor(series(values), DAILY_POLICY, dayAfter(values)))
        assertThat(baseline.windowStart).isEqualTo(START.minusDays(14))
        assertThat(baseline.sampleDays).isEqualTo(14)
    }

    @Test
    fun `constant readings are widened to the minimum half width`() {
        val policy = TypicalRangePolicy.PersonalBaseline(windowDays = 28, minimumDays = 14, minimumHalfWidth = 2.0)
        val values = List(28) { 100.0 }
        val baseline = available(BaselineCalculator.baselineFor(series(values), policy, dayAfter(values)))
        assertThat(baseline.low).isEqualTo(98.0)
        assertThat(baseline.high).isEqualTo(102.0)
        assertThat(baseline.widenedToMinimum).isTrue()
    }

    @Test
    fun `widening applies per side`() {
        // Spread only above the median: the low edge is widened, the high edge is the 90th percentile.
        val policy = TypicalRangePolicy.PersonalBaseline(windowDays = 28, minimumDays = 14, minimumHalfWidth = 2.0)
        val values = List(28) { if (it < 20) 100.0 else 120.0 }
        val baseline = available(BaselineCalculator.baselineFor(series(values), policy, dayAfter(values)))
        assertThat(baseline.median).isEqualTo(100.0)
        assertThat(baseline.low).isEqualTo(98.0)
        assertThat(baseline.high).isEqualTo(120.0)
        assertThat(baseline.widenedToMinimum).isTrue()
    }

    @Test
    fun `widening only the high edge is reported too`() {
        val policy = TypicalRangePolicy.PersonalBaseline(windowDays = 28, minimumDays = 14, minimumHalfWidth = 2.0)
        val values = List(28) { if (it < 20) 100.0 else 80.0 }
        val baseline = available(BaselineCalculator.baselineFor(series(values), policy, dayAfter(values)))
        assertThat(baseline.low).isEqualTo(80.0)
        assertThat(baseline.high).isEqualTo(102.0)
        assertThat(baseline.widenedToMinimum).isTrue()
    }

    @Test
    fun `one extreme day does not stretch the range`() {
        val values = STEADY_28.dropLast(1) + 1000.0
        val baseline = available(BaselineCalculator.baselineFor(series(values), DAILY_POLICY, dayAfter(values)))
        assertThat(baseline.high).isEqualTo(110.0)
    }

    @Test
    fun `range contains its edges`() {
        val baseline = available(BaselineCalculator.baselineFor(series(STEADY_28), DAILY_POLICY, dayAfter(STEADY_28)))
        assertThat(100.0 in baseline).isTrue()
        assertThat(110.0 in baseline).isTrue()
        assertThat(110.5 in baseline).isFalse()
        assertThat(99.5 in baseline).isFalse()
    }
}
