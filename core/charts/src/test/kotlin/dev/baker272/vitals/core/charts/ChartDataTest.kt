package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricId
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartDataTest {
    private val start = LocalDate.of(2026, 1, 5)

    private fun data(vararg values: Double?, range: UsualRange? = null) =
        ChartData(values.mapIndexed { i, v -> ChartPoint(start.plusDays(i.toLong()), v) }, range)

    @Test
    fun `gaps split the series into runs`() {
        val segments = data(1.0, 2.0, null, null, 5.0, null, 7.0, 8.0).segments()
        assertEquals(
            listOf(ChartSegment(0, listOf(1.0, 2.0)), ChartSegment(4, listOf(5.0)), ChartSegment(6, listOf(7.0, 8.0))),
            segments
        )
    }

    @Test
    fun `all missing has no segments`() {
        assertTrue(data(null, null).segments().isEmpty())
    }

    @Test
    fun `missing days are never turned into zeros`() {
        val series = DailySeries(
            MetricId.STEPS,
            listOf(
                DailyValue.Present(start, 100.0, sampleCount = 3),
                DailyValue.Missing(start.plusDays(1)),
                DailyValue.Present(start.plusDays(2), 0.0, sampleCount = 1)
            )
        )
        assertEquals(listOf(100.0, null, 0.0), ChartData.from(series).points.map { it.value })
    }

    @Test
    fun `non consecutive days are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            ChartData(listOf(ChartPoint(start, 1.0), ChartPoint(start.plusDays(2), 1.0)))
        }
    }

    @Test
    fun `usual range rejects inverted bounds`() {
        assertThrows(IllegalArgumentException::class.java) { UsualRange(5.0, 1.0) }
    }

    @Test
    fun `bar range starts at zero and covers the band`() {
        val range = data(100.0, 300.0, range = UsualRange(200.0, 500.0)).yRange(zeroBased = true)
        assertEquals(0.0..500.0, range)
    }

    @Test
    fun `line range is padded and always contains the whole band`() {
        val range = data(50.0, 60.0, range = UsualRange(40.0, 90.0)).yRange(zeroBased = false)
        assertTrue(range.start < 40.0 && range.endInclusive > 90.0)
    }

    @Test
    fun `flat line still gets a visible range`() {
        val range = data(70.0, 70.0).yRange(zeroBased = false)
        assertTrue(range.start < 70.0 && range.endInclusive > 70.0)
    }
}
