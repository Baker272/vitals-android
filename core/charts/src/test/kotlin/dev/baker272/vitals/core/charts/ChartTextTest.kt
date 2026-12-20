package dev.baker272.vitals.core.charts

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ChartTextTest {
    private val start = LocalDate.of(2026, 12, 8)
    private val fmt: (Double) -> String = { "%,.0f".format(Locale.US, it) }

    private fun data(vararg values: Double?, range: UsualRange? = null) =
        ChartData(values.mapIndexed { i, v -> ChartPoint(start.plusDays(i.toLong()), v) }, range)

    @Test
    fun `summary says mostly within the usual range`() {
        val d = data(4210.0, 8000.0, 9000.0, 7000.0, 11830.0, 8500.0, 9100.0, range = UsualRange(4000.0, 12000.0))
        assertEquals(
            "Steps, last 7 days, from 4,210 to 11,830, latest 9,100, mostly within your usual range.",
            ChartText.summary("Steps", d, fmt)
        )
    }

    @Test
    fun `summary says mostly above and below with neutral words`() {
        val range = UsualRange(100.0, 200.0)
        assertEquals(
            "Weight, last 3 days, from 250 to 300, latest 280, mostly above your usual range.",
            ChartText.summary("Weight", data(250.0, 300.0, 280.0, range = range), fmt)
        )
        assertEquals(
            "Weight, last 3 days, from 10 to 30, latest 30, mostly below your usual range.",
            ChartText.summary("Weight", data(10.0, 20.0, 30.0, range = range), fmt)
        )
        assertEquals(
            "Weight, last 2 days, from 50 to 300, latest 300, sometimes above and sometimes below your usual range.",
            ChartText.summary("Weight", data(50.0, 300.0, range = range), fmt)
        )
    }

    @Test
    fun `summary counts missing days and handles no data`() {
        assertEquals(
            "Steps, last 3 days, from 1 to 2, latest 2, 1 day with no data.",
            ChartText.summary("Steps", data(1.0, null, 2.0), fmt)
        )
        assertEquals("Steps, last 2 days, no data.", ChartText.summary("Steps", data(null, null), fmt))
        assertEquals("Steps, last 1 day, steady at 5.", ChartText.summary("Steps", data(5.0), fmt))
    }

    @Test
    fun `scrub label uses a readable day and marks gaps`() {
        assertEquals("Tue 8 Dec: 7,420", ChartText.scrub(ChartPoint(start, 7420.0), fmt, Locale.US))
        assertEquals("Tue 8 Dec: No data", ChartText.scrub(ChartPoint(start, null), fmt, Locale.US))
    }

    @Test
    fun `summary names the day of the latest reading when the last days are gaps`() {
        assertEquals(
            "Steps, last 3 days, from 1 to 2, latest 2 on Wed 9 Dec, 1 day with no data.",
            ChartText.summary("Steps", data(1.0, 2.0, null), fmt, Locale.US)
        )
    }

    @Test
    fun `spoken selection is a plain phrase`() {
        assertEquals("Tue 8 Dec, 7,420", ChartText.spoken(ChartPoint(start, 7420.0), fmt, Locale.US))
        assertEquals("Tue 8 Dec, no data", ChartText.spoken(ChartPoint(start, null), fmt, Locale.US))
    }

    @Test
    fun `axis day label is never blank, whatever the position`() {
        val startEpochDay = start.toEpochDay()
        assertEquals("Tue 8 Dec", ChartText.dayAt(startEpochDay, 0.0, Locale.US))
        assertEquals("Wed 9 Dec", ChartText.dayAt(startEpochDay, 1.0, Locale.US))
        // Positions past the end of the data are valid: the chart can still be drawing a longer, older model.
        assertEquals("Thu 7 Jan", ChartText.dayAt(startEpochDay, 30.0, Locale.US))
        assertEquals("-", ChartText.dayAt(null, 3.0, Locale.US))
    }
}
