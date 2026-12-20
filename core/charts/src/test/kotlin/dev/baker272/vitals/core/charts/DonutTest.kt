package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.HeartRateBand
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DonutTest {
    private fun slice(value: Double) = DonutSlice("s", value, "$value")

    @Test
    fun `arcs add up to one turn and skip empty slices`() {
        val arcs = DonutGeometry.arcs(listOf(slice(1.0), slice(0.0), slice(3.0)))
        assertEquals(listOf(0, 2), arcs.map { it.index })
        val last = arcs.last()
        assertEquals(360f, last.startDegrees + last.sweepDegrees + 1f, 0.01f)
        assertEquals(90f - 2f, arcs.first().sweepDegrees, 0.01f)
    }

    @Test
    fun `one slice fills the ring with no gap`() {
        val arc = DonutGeometry.arcs(listOf(slice(5.0))).single()
        assertEquals(0f, arc.startDegrees, 0.01f)
        assertEquals(360f, arc.sweepDegrees, 0.01f)
    }

    @Test
    fun `all empty gives no arcs`() {
        assertTrue(DonutGeometry.arcs(listOf(slice(0.0), slice(0.0))).isEmpty())
    }

    @Test
    fun `a tap finds the slice clockwise from the top`() {
        val arcs = DonutGeometry.arcs(listOf(slice(1.0), slice(1.0)))
        assertEquals(0, DonutGeometry.sliceAt(50f, -50f, 40f, 100f, arcs))
        assertEquals(1, DonutGeometry.sliceAt(-50f, 50f, 40f, 100f, arcs))
        assertNull(DonutGeometry.sliceAt(0f, 0f, 40f, 100f, arcs))
        assertNull(DonutGeometry.sliceAt(200f, 0f, 40f, 100f, arcs))
    }

    @Test
    fun `ring fractions keep headroom and contain the usual range`() {
        val f = DonutGeometry.ringFractions(7420.0, 6200.0, 8600.0)
        assertTrue(f.value < f.usualEnd && f.usualStart < f.value)
        assertTrue(f.usualEnd < 1f)
    }

    @Test
    fun `ring summary says where the value is`() {
        fun ring(v: Double) = UsualRingContent("Steps today", v, 6200.0, 8600.0, "%,.0f".format(v), "steps so far", "Usual 6,200 to 8,600")
        assertTrue(ring(7000.0).summary.endsWith("You are inside it."))
        assertTrue(ring(5000.0).summary.endsWith("You are below it."))
        assertTrue(ring(9000.0).summary.endsWith("You are above it."))
    }

    @Test
    fun `zoned heart rate bands use zone labels`() {
        val bands = listOf(
            HeartRateBand(null, 95, null, Duration.ofHours(9)),
            HeartRateBand(95, 114, 1, Duration.ofHours(3)),
            HeartRateBand(114, 133, 2, Duration.ofMinutes(90)),
            HeartRateBand(133, 152, 3, Duration.ofMinutes(25))
        )
        val content = DonutSlices.heartRateBands(bands)
        assertEquals(listOf("Below 95 bpm", "Zone 1", "Zone 2", "Zone 3"), content.slices.map { it.label })
        assertEquals("13 h 55 min", content.centerValue)
        assertEquals(
            "Heart rate today, 13 h 55 min with readings: below 95 bpm 9 h, zone 1 3 h, zone 2 1 h 30 min, zone 3 25 min.",
            content.summary
        )
    }

    @Test
    fun `plain heart rate bands read as bpm ranges`() {
        val bands = listOf(
            HeartRateBand(null, 60, null, Duration.ofHours(1)),
            HeartRateBand(100, 120, null, Duration.ofMinutes(30)),
            HeartRateBand(180, null, null, Duration.ofMinutes(5))
        )
        val content = DonutSlices.heartRateBands(bands)
        assertEquals(listOf("Below 60 bpm", "100 to 120 bpm", "180 bpm and up"), content.slices.map { it.label })
    }

    @Test
    fun `parts of day keeps the order and the total`() {
        val content = DonutSlices.partsOfDay("Steps today", "steps", PartsOfDay(2800.0, 3600.0, 1020.0)) {
            "%,.0f".format(java.util.Locale.US, it)
        }
        assertEquals(listOf("Morning", "Afternoon", "Evening"), content.slices.map { it.label })
        assertEquals("7,420", content.centerValue)
    }

    @Test
    fun `no data reads as no data`() {
        val content = DonutSlices.heartRateBands(emptyList())
        assertEquals("Heart rate today, no data.", content.summary)
    }
}
