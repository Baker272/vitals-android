package dev.baker272.vitals.data.repository

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Test

class DailySeriesBuilderTest {
    private val origin = DataOrigin("com.example.synthetic.watch")
    private val offset = ZoneOffset.ofHours(-5)
    private val day = LocalDate.of(2030, 1, 10)

    private fun reading(metric: MetricId, iso: String, value: Double): Measurement {
        val t = RecordTime(Instant.parse(iso), offset)
        return Measurement("$metric-$iso", metric, t, t, value, origin)
    }

    @Test
    fun missingDaysAreMissingNotZero() {
        val series = DailySeriesBuilder.build(
            MetricId.STEPS,
            day..day.plusDays(2),
            listOf(reading(MetricId.STEPS, "2030-01-10T15:00:00Z", 100.0))
        )
        assertThat(series.days[0]).isEqualTo(DailyValue.Present(day, 100.0, sampleCount = 1))
        assertThat(series.days[1]).isEqualTo(DailyValue.Missing(day.plusDays(1)))
        assertThat(series.days).hasSize(3)
    }

    @Test
    fun readingsLandOnTheirLocalDay() {
        // 03:00 UTC on the 11th is still the evening of the 10th at UTC-5.
        val series = DailySeriesBuilder.build(
            MetricId.STEPS,
            day..day.plusDays(1),
            listOf(reading(MetricId.STEPS, "2030-01-11T03:00:00Z", 50.0))
        )
        assertThat(series.days[0]).isInstanceOf(DailyValue.Present::class.java)
        assertThat(series.days[1]).isInstanceOf(DailyValue.Missing::class.java)
    }

    @Test
    fun sumMetricsPreferSourceTotals() {
        val readings =
            listOf(reading(MetricId.STEPS, "2030-01-10T15:00:00Z", 100.0), reading(MetricId.STEPS, "2030-01-10T15:05:00Z", 100.0))
        val series = DailySeriesBuilder.build(MetricId.STEPS, day..day, readings, totals = mapOf(day to 120.0))
        assertThat((series.days.single() as DailyValue.Present).value).isEqualTo(120.0)
    }

    @Test
    fun rangeAverageAndLatestAggregations() {
        val hr =
            listOf(reading(MetricId.HEART_RATE, "2030-01-10T15:00:00Z", 60.0), reading(MetricId.HEART_RATE, "2030-01-10T16:00:00Z", 100.0))
        val range = DailySeriesBuilder.build(MetricId.HEART_RATE, day..day, hr).days.single() as DailyValue.Present
        assertThat(range.value).isEqualTo(80.0)
        assertThat(range.min).isEqualTo(60.0)
        assertThat(range.max).isEqualTo(100.0)

        val weights = listOf(reading(MetricId.WEIGHT, "2030-01-10T20:00:00Z", 81.0), reading(MetricId.WEIGHT, "2030-01-10T13:00:00Z", 80.0))
        val latest = DailySeriesBuilder.build(MetricId.WEIGHT, day..day, weights).days.single() as DailyValue.Present
        assertThat(latest.value).isEqualTo(81.0)
    }

    @Test
    fun rangesBecomeAverageWithMinAndMax() {
        val series =
            DailySeriesBuilder.buildFromRanges(MetricId.HEART_RATE, day..day.plusDays(1), mapOf(day to DailyRange(50.0, 120.0, 70.0, 288)))
        assertThat(series.days).containsExactly(
            DailyValue.Present(day, 70.0, min = 50.0, max = 120.0, sampleCount = 288),
            DailyValue.Missing(day.plusDays(1))
        ).inOrder()
    }
}
