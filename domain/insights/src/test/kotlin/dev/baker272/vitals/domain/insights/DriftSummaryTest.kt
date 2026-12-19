package dev.baker272.vitals.domain.insights

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import java.time.LocalDate
import org.junit.jupiter.api.Test

class DriftSummaryTest {
    private val today = LocalDate.of(2030, 3, 1)

    private fun steps(days: Int, value: (Int) -> Double): DailySeries = DailySeries(
        MetricId.STEPS,
        List(days) { i ->
            val date = today.minusDays((days - i).toLong())
            DailyValue.Present(date, value(i), sampleCount = 1)
        }
    )

    @Test
    fun `a metric with no usual range has no summary`() {
        val series = DailySeries(MetricId.HEART_RATE, listOf(DailyValue.Missing(today)))
        assertThat(DriftSummaries.of(series, MetricCatalog[MetricId.HEART_RATE], today)).isNull()
    }

    @Test
    fun `too few days is learning without a baseline`() {
        val summary = DriftSummaries.of(steps(5) { 8000.0 }, MetricCatalog[MetricId.STEPS], today)
        assertThat(summary?.status).isEqualTo(DriftStatus.LEARNING)
        assertThat(summary?.baseline).isNull()
    }

    @Test
    fun `steady readings give a steady summary with the usual range`() {
        val summary = DriftSummaries.of(steps(40) { if (it % 2 == 0) 8000.0 else 9000.0 }, MetricCatalog[MetricId.STEPS], today)
        assertThat(summary?.status).isEqualTo(DriftStatus.STEADY)
        assertThat(summary?.baseline).isNotNull()
        assertThat(summary?.windowDays).isEqualTo(28)
    }

    @Test
    fun `days well above the range report above`() {
        val summary = DriftSummaries.of(steps(40) { if (it < 33) 8000.0 else 20000.0 }, MetricCatalog[MetricId.STEPS], today)
        assertThat(summary?.status).isEqualTo(DriftStatus.ABOVE)
    }

    @Test
    fun `days well below the range report below`() {
        val summary = DriftSummaries.of(steps(40) { if (it < 33) 8000.0 else 1000.0 }, MetricCatalog[MetricId.STEPS], today)
        assertThat(summary?.status).isEqualTo(DriftStatus.BELOW)
    }

    @Test
    fun `an old last reading gives no summary`() {
        val old = DailySeries(
            MetricId.STEPS,
            List(30) { DailyValue.Present(today.minusDays(60L - it), 8000.0, sampleCount = 1) } +
                List(30) { DailyValue.Missing(today.minusDays(30L - it)) }
        )
        assertThat(DriftSummaries.of(old, MetricCatalog[MetricId.STEPS], today)).isNull()
    }
}
