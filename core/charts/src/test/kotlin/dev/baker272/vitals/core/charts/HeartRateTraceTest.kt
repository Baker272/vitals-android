package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.HeartRateBand
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartRateTraceTest {
    private fun point(seconds: Long, bpm: Double) = WorkoutHeartRatePoint(Duration.ofSeconds(seconds), bpm)

    @Test
    fun `readings ten seconds apart make one line`() {
        val trace = HeartRateTrace.of(listOf(point(0, 100.0), point(10, 120.0), point(20, 110.0)))
        assertEquals(1, trace.lines.size)
        assertEquals(3, trace.lines.single().size)
        assertTrue(trace.dots.isEmpty())
        assertEquals(100, trace.minBpm)
        assertEquals(120, trace.maxBpm)
        assertEquals(Duration.ofSeconds(20), trace.length)
    }

    @Test
    fun `a hole longer than thirty seconds breaks the line`() {
        val trace = HeartRateTrace.of(listOf(point(0, 100.0), point(10, 100.0), point(60, 100.0), point(70, 100.0)))
        assertEquals(2, trace.lines.size)
        assertEquals(10f / 70f, trace.lines[0].last().x, 0.001f)
    }

    @Test
    fun `a hole of exactly thirty seconds still joins`() {
        val trace = HeartRateTrace.of(listOf(point(0, 100.0), point(30, 110.0)))
        assertEquals(1, trace.lines.size)
    }

    @Test
    fun `a lone reading is a dot`() {
        val trace = HeartRateTrace.of(listOf(point(0, 100.0), point(10, 100.0), point(100, 110.0)))
        assertEquals(1, trace.lines.size)
        assertEquals(1, trace.dots.size)
    }

    @Test
    fun `higher bpm sits nearer the top and input order does not matter`() {
        val trace = HeartRateTrace.of(listOf(point(20, 140.0), point(0, 100.0), point(10, 120.0)))
        val line = trace.lines.single()
        assertEquals(0f, line.first().x, 0f)
        assertEquals(1f, line.last().x, 0f)
        assertTrue(line.last().y < line.first().y)
    }

    @Test
    fun `unusable readings are ignored and nothing left is empty`() {
        assertTrue(HeartRateTrace.of(emptyList()).isEmpty)
        assertTrue(HeartRateTrace.of(listOf(point(0, 0.0), point(10, Double.NaN))).isEmpty)
    }

    @Test
    fun `summary describes range and length`() {
        val trace = HeartRateTrace.of(listOf(point(0, 92.4), point(600, 170.2)))
        assertEquals(
            "Heart rate during the workout, 92 to 171 bpm over 10 min. Gaps are times the watch took no reading.",
            HeartRateText.summary(trace)
        )
    }

    private fun band(low: Int?, high: Int?, zone: Int?, minutes: Long) = HeartRateBand(low, high, zone, Duration.ofMinutes(minutes))

    @Test
    fun `zone bands keep their numbers and show time below zone 1 only when there is some`() {
        val bands = listOf(band(null, 95, null, 0), band(95, 114, 1, 5), band(114, 133, 2, 0), band(133, 152, 3, 10))
        val slices = ZoneBreakdown.fromBands(bands).slices
        assertEquals(listOf("Zone 1", "Zone 2", "Zone 3"), slices.map { it.label })
        assertEquals("Zone 1, 95 to 113 bpm", slices.first().line)
        val below = ZoneBreakdown.fromBands(listOf(band(null, 95, null, 3), band(95, null, 1, 5))).slices
        assertEquals("Below zone 1, under 95 bpm", below.first().line)
    }

    @Test
    fun `plain bands are named by range and trimmed at both ends`() {
        val bands =
            listOf(
                band(null, 60, null, 0),
                band(60, 80, null, 0),
                band(80, 100, null, 4),
                band(100, 120, null, 0),
                band(120, 140, null, 6),
                band(140, null, null, 0)
            )
        val slices = ZoneBreakdown.fromBands(bands).slices
        assertEquals(listOf("80 to 99 bpm", "100 to 119 bpm", "120 to 139 bpm"), slices.map { it.line })
        assertTrue(ZoneBreakdown.fromBands(listOf(band(null, 60, null, 0))).slices.isEmpty())
    }
}
