package dev.baker272.vitals.core.charts

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HeartRateZonesTest {
    private fun span(bpm: Double, minutes: Long) = HeartRateSpan(bpm, Duration.ofMinutes(minutes))

    @Test
    fun `spans land in zones by share of max heart rate`() {
        val zones = ZoneBreakdown.byMaxHeartRate(
            200,
            listOf(span(90.0, 10), span(120.0, 5), span(130.0, 20), span(150.0, 8), span(170.0, 4), span(190.0, 3))
        )
        assertEquals(
            listOf(10L, 25L, 8L, 4L, 3L),
            zones.slices.map { it.duration.toMinutes() }
        )
        assertEquals(Duration.ofMinutes(50), zones.total)
    }

    @Test
    fun `zone edges are inclusive at the low end`() {
        val zones = ZoneBreakdown.byMaxHeartRate(200, listOf(span(120.0, 1), span(119.0, 1), span(180.0, 1)))
        assertEquals(listOf(1L, 1L, 0L, 0L, 1L), zones.slices.map { it.duration.toMinutes() })
    }

    @Test
    fun `range text is readable`() {
        val zones = ZoneBreakdown.byMaxHeartRate(200, emptyList())
        assertEquals("0 to 119 bpm", zones.slices[0].rangeText)
        assertEquals("120 to 139 bpm", zones.slices[1].rangeText)
        assertEquals("180 bpm and up", zones.slices[4].rangeText)
        assertEquals("Zone 5", zones.slices[4].label)
    }

    @Test
    fun `summary names empty zones and handles no data`() {
        val zones = ZoneBreakdown.byMaxHeartRate(200, listOf(span(130.0, 20), span(150.0, 8)))
        assertEquals(
            "Heart rate zones, 28 min in total. Zone 1 none, zone 2 20 min, zone 3 8 min, zone 4 none, zone 5 none.",
            ZoneText.summary(zones)
        )
        assertEquals("Heart rate zones, no heart rate data.", ZoneText.summary(ZoneBreakdown.byMaxHeartRate(200, emptyList())))
    }

    @Test
    fun `bad input is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { ZoneBreakdown.byMaxHeartRate(0, emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { HeartRateSpan(-1.0, Duration.ZERO) }
    }
}
