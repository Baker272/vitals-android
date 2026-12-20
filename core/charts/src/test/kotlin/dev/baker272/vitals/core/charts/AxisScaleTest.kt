package dev.baker272.vitals.core.charts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AxisScaleTest {
    @Test
    fun `a distance week gets round ticks, not nine labels`() {
        val scale = AxisScale.of(0.0..2.98)
        assertEquals(0.0, scale.min, 1e-9)
        assertEquals(1.0, scale.step, 1e-9)
        assertEquals(3.0, scale.max, 1e-9)
        assertEquals(3.0, (scale.max - scale.min) / scale.step, 1e-9)
    }

    @Test
    fun `tick count stays small across magnitudes`() {
        listOf(0.0..1.0, 0.0..9_300.0, 47.3..83.1, 96.2..99.4, 0.0..24_000.0).forEach { range ->
            val scale = AxisScale.of(range)
            val ticks = (scale.max - scale.min) / scale.step
            assertTrue("$range gave $ticks ticks", ticks in 2.0..7.0)
            assertTrue(scale.min <= range.start + 1e-9 && scale.max >= range.endInclusive - 1e-9)
        }
    }

    @Test
    fun `bounds are multiples of the step`() {
        val scale = AxisScale.of(47.3..83.1)
        assertEquals(0.0, scale.min % scale.step, 1e-9)
        assertEquals(0.0, scale.max % scale.step, 1e-9)
    }

    @Test
    fun `a flat range still has a usable axis`() {
        val scale = AxisScale.of(1.0..1.0)
        assertTrue(scale.max > scale.min)
        assertTrue(scale.step > 0.0)
    }

    @Test
    fun `chart data axis contains the band`() {
        val data = ChartFixtures.wave(days = 7, center = 71.0, swing = 1.0, range = UsualRange(60.0, 90.0))
        val scale = data.axisScale(zeroBased = false)
        assertTrue(scale.min <= 60.0 && scale.max >= 90.0)
    }

    @Test
    fun `a sleep axis in seconds uses whole hours`() {
        val scale = AxisScale.of(2.5 * 3600..11.1 * 3600, AxisScale.SECONDS_STEPS)
        assertEquals(0.0, scale.step % 3600.0, 1e-9)
        assertEquals(0.0, scale.min % 3600.0, 1e-9)
        assertEquals(0.0, scale.max % 3600.0, 1e-9)
        assertTrue((scale.max - scale.min) / scale.step <= 6.0)
    }
}
