package dev.baker272.vitals.core.charts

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
    fun `heart rate day summary lists every range in words`() {
        val content = DonutSlices.heartRateDay(Duration.ofHours(8), Duration.ofHours(4), Duration.ofMinutes(90), Duration.ofMinutes(25))
        assertEquals("12 h 55 min", content.centerValue)
        assertEquals(
            "Heart rate today by range, 12 h 55 min with readings: resting 8 h, light 4 h, moderate 1 h 30 min, high 25 min.",
            content.summary
        )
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
        val content = DonutSlices.heartRateDay(Duration.ZERO, Duration.ZERO, Duration.ZERO, Duration.ZERO)
        assertEquals("Heart rate today by range, no data.", content.summary)
    }
}
