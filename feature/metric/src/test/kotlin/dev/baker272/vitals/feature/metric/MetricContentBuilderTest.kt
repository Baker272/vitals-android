package dev.baker272.vitals.feature.metric

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.HeartRateBand
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import dev.baker272.vitals.domain.insights.DriftStatus
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Test

class MetricContentBuilderTest {
    private val today = LocalDate.of(2030, 1, 31)

    private fun builder(metric: MetricId) = MetricContentBuilder(metric, today, ValueText(UnitSystem.US, Locale.US), Locale.US)

    /** Sixty days ending today; [value] returns null for a missing day. */
    private fun series(metric: MetricId, value: (Int) -> Double?) = DailySeries(
        metric,
        List(60) { i ->
            val date = today.minusDays((59 - i).toLong())
            value(i)?.let { DailyValue.Present(date, it, sampleCount = 1) } ?: DailyValue.Missing(date)
        }
    )

    private fun ready(state: MetricUiState) = (state as MetricUiState.Ready).content

    @Test
    fun `week of steps has a total, average and chart of seven days`() {
        val state = builder(MetricId.STEPS).build(
            MetricRange.WEEK,
            series(MetricId.STEPS) {
                8000.0 + it % 2 * 1000
            },
            emptyList(),
            "Updated just now"
        )
        val content = ready(state)
        assertThat(content.chart?.points).hasSize(7)
        assertThat(content.stats.map { it.kind }).containsExactly(
            StatKind.TOTAL,
            StatKind.AVERAGE,
            StatKind.LOWEST,
            StatKind.HIGHEST,
            StatKind.DAYS_WITH_DATA
        ).inOrder()
        assertThat(content.stats.last().text).isEqualTo("7 of 7")
        assertThat(content.headline.kind).isEqualTo(HeadlineKind.AVERAGE)
        assertThat(content.status).isEqualTo(DriftStatus.STEADY)
        assertThat(content.chart?.usualRange).isNotNull()
    }

    @Test
    fun `month chart covers thirty days and keeps gaps as gaps`() {
        val content = ready(
            builder(MetricId.STEPS).build(
                MetricRange.MONTH,
                series(MetricId.STEPS) {
                    if (it ==
                        40
                    ) {
                        null
                    } else {
                        8000.0
                    }
                },
                emptyList(),
                ""
            )
        )
        assertThat(content.chart?.points).hasSize(30)
        assertThat(content.chart?.points?.count { it.value == null }).isEqualTo(1)
        assertThat(content.stats.last().text).isEqualTo("29 of 30")
    }

    @Test
    fun `day view shows the latest day, no chart and the day's readings`() {
        val content = ready(builder(MetricId.STEPS).build(MetricRange.DAY, series(MetricId.STEPS) { 8000.0 }, emptyList(), ""))
        assertThat(content.chart).isNull()
        assertThat(content.headline.kind).isEqualTo(HeadlineKind.LATEST)
        assertThat(content.headline.isToday).isTrue()
        assertThat(content.headline.value.text).isEqualTo("8,000")
    }

    @Test
    fun `latest day reads as a date when today has no data`() {
        val state = builder(MetricId.WEIGHT).build(
            MetricRange.DAY,
            series(MetricId.WEIGHT) {
                if (it ==
                    55
                ) {
                    80.0
                } else {
                    null
                }
            },
            emptyList(),
            ""
        )
        // Only weight readings older than today exist, so the latest day is not today.
        val content = ready(state)
        assertThat(content.headline.isToday).isFalse()
        assertThat(content.headline.dayText).isEqualTo("Sun 27 Jan")
        assertThat(content.headline.value.text).isEqualTo("176.4 lb")
    }

    @Test
    fun `heart rate and blood oxygen have no usual range or badge`() {
        for (metric in NO_USUAL_RANGE) {
            val content = ready(builder(metric).build(MetricRange.WEEK, series(metric) { 70.0 }, emptyList(), ""))
            assertThat(content.status).isNull()
            assertThat(content.usual).isNull()
            assertThat(content.chart?.usualRange).isNull()
        }
    }

    @Test
    fun `no data in the window is a state, not zeros`() {
        val state = builder(MetricId.STEPS).build(MetricRange.WEEK, series(MetricId.STEPS) { null }, emptyList(), "")
        assertThat(state).isInstanceOf(MetricUiState.NoData::class.java)
    }

    @Test
    fun `data only older than the range shows no data for that range`() {
        val state = builder(MetricId.WEIGHT).build(
            MetricRange.WEEK,
            series(MetricId.WEIGHT) {
                if (it <
                    20
                ) {
                    80.0
                } else {
                    null
                }
            },
            emptyList(),
            ""
        )
        assertThat(state).isInstanceOf(MetricUiState.NoData::class.java)
    }

    private fun reading(metric: MetricId, packageName: String): Measurement {
        val time = RecordTime(Instant.parse("2030-01-31T10:00:00Z"), ZoneOffset.UTC)
        return Measurement(
            "synthetic-$packageName",
            metric,
            time,
            time,
            100.0,
            DataOrigin(packageName, RecordingMethod.AUTOMATICALLY_RECORDED)
        )
    }

    @Test
    fun `total with several writers has no single source`() {
        val readings =
            listOf(reading(MetricId.DISTANCE, "com.example.synthetic.one"), reading(MetricId.DISTANCE, "com.example.synthetic.two"))
        val content = ready(builder(MetricId.DISTANCE).build(MetricRange.DAY, series(MetricId.DISTANCE) { 1000.0 }, readings, "Updated"))
        assertThat(content.source).isNull()
    }

    @Test
    fun `total with one writer names it`() {
        val readings = listOf(reading(MetricId.DISTANCE, "com.android.healthconnect.phone.synthetic"))
        val content = ready(builder(MetricId.DISTANCE).build(MetricRange.DAY, series(MetricId.DISTANCE) { 1000.0 }, readings, "Updated"))
        assertThat(content.source).isEqualTo("this phone, recorded automatically")
    }

    private fun stepsAt(hour: Int, value: Double): Measurement {
        val time = RecordTime(Instant.parse("2030-01-31T%02d:30:00Z".format(hour)), ZoneOffset.UTC)
        return Measurement(
            "synthetic-$hour",
            MetricId.STEPS,
            time,
            time,
            value,
            DataOrigin("synthetic.writer", RecordingMethod.AUTOMATICALLY_RECORDED)
        )
    }

    @Test
    fun `steps day view splits the day total into parts of the day`() {
        val readings = listOf(stepsAt(8, 2000.0), stepsAt(14, 3000.0), stepsAt(19, 1000.0))
        val content = ready(builder(MetricId.STEPS).build(MetricRange.DAY, series(MetricId.STEPS) { 12000.0 }, readings, ""))
        val donut = (content.dayChart as DayChart.Donut).content
        assertThat(donut.slices.map { it.label }).containsExactly("Morning", "Afternoon", "Evening").inOrder()
        assertThat(donut.slices.map { it.value.toInt() }).containsExactly(4000, 6000, 2000).inOrder()
        assertThat(donut.centerValue).isEqualTo("12,000")
    }

    @Test
    fun `steps day view without readings falls back to the ring`() {
        val content = ready(builder(MetricId.STEPS).build(MetricRange.DAY, series(MetricId.STEPS) { 8000.0 }, emptyList(), ""))
        assertThat(content.dayChart).isInstanceOf(DayChart.Ring::class.java)
    }

    @Test
    fun `heart rate day view has no circle and week keeps its bars`() {
        val hr = ready(builder(MetricId.HEART_RATE).build(MetricRange.DAY, series(MetricId.HEART_RATE) { 62.0 }, emptyList(), ""))
        assertThat(hr.dayChart).isNull()
        val week = ready(builder(MetricId.STEPS).build(MetricRange.WEEK, series(MetricId.STEPS) { 8000.0 }, emptyList(), ""))
        assertThat(week.dayChart).isNull()
        assertThat(week.chart).isNotNull()
    }

    @Test
    fun `Samsung scores carry Samsung in the title and never a badge or usual range`() {
        val content =
            ready(builder(MetricId.ENERGY_SCORE).build(MetricRange.WEEK, series(MetricId.ENERGY_SCORE) { 70.0 + it % 3 }, emptyList(), ""))
        assertThat(content.title).isEqualTo("Samsung energy score")
        assertThat(content.status).isNull()
        assertThat(content.usual).isNull()
        assertThat(content.chart?.usualRange).isNull()
        assertThat(titleOf(MetricId.SLEEP_SCORE)).isEqualTo("Samsung sleep score")
    }

    @Test
    fun `skin temperature becomes a signed difference from the usual`() {
        val absolute = series(MetricId.SKIN_TEMPERATURE) { if (it == 59) 33.4 else 33.0 + (it % 3) * 0.1 }
        val delta = requireNotNull(SkinTemperatureDelta.of(absolute, today))
        val content = ready(
            MetricContentBuilder(
                MetricId.SKIN_TEMPERATURE,
                today,
                ValueText(UnitSystem.US, Locale.US),
                Locale.US,
                MetricUnit.DEGREES_CELSIUS_DELTA
            )
                .build(MetricRange.DAY, delta, emptyList(), "")
        )
        assertThat(content.unit).isEqualTo(MetricUnit.DEGREES_CELSIUS_DELTA)
        assertThat(content.headline.value.text).startsWith("+")
        assertThat(content.headline.value.text).endsWith("°F")
        assertThat(content.status).isNull()
        assertThat(content.readings).isEmpty()
    }

    @Test
    fun `skin temperature with too few days has no usual and so no difference`() {
        val few = DailySeries(
            MetricId.SKIN_TEMPERATURE,
            List(60) { i ->
                val date = today.minusDays((59 - i).toLong())
                if (i >= 55) DailyValue.Present(date, 33.0, sampleCount = 1) else DailyValue.Missing(date)
            }
        )
        assertThat(SkinTemperatureDelta.of(few, today)).isNull()
    }

    @Test
    fun `skin temperature readings are never listed as absolute values`() {
        val reading = reading(MetricId.SKIN_TEMPERATURE, "com.sec.android.app.shealth")
        val absolute = series(MetricId.SKIN_TEMPERATURE) { 33.0 + (it % 3) * 0.1 }
        val delta = requireNotNull(SkinTemperatureDelta.of(absolute, today))
        val content = ready(
            MetricContentBuilder(
                MetricId.SKIN_TEMPERATURE,
                today,
                ValueText(UnitSystem.US, Locale.US),
                Locale.US,
                MetricUnit.DEGREES_CELSIUS_DELTA
            )
                .build(MetricRange.DAY, delta, listOf(reading), "")
        )
        assertThat(content.readings).isEmpty()
        assertThat(content.source).isEqualTo("Samsung Health, recorded automatically")
    }

    private fun hrDonut(bands: List<HeartRateBand>): DayChart? = ready(
        builder(MetricId.HEART_RATE).build(MetricRange.DAY, series(MetricId.HEART_RATE) { 62.0 }, emptyList(), "", bands)
    ).dayChart

    @Test
    fun `heart rate day view shows zones when the bands are zoned`() {
        val bands = listOf(
            HeartRateBand(null, 95, null, Duration.ofHours(9)),
            HeartRateBand(95, 114, 1, Duration.ofHours(3))
        )
        val donut = (hrDonut(bands) as DayChart.Donut).content
        assertThat(donut.slices.map { it.label }).containsExactly("Below 95 bpm", "Zone 1").inOrder()
    }

    @Test
    fun `heart rate day view shows bpm bands without a max`() {
        val bands = listOf(HeartRateBand(100, 120, null, Duration.ofMinutes(40)))
        val donut = (hrDonut(bands) as DayChart.Donut).content
        assertThat(donut.slices.map { it.label }).containsExactly("100 to 120 bpm")
    }

    @Test
    fun `heart rate day view has no donut when no time is in any band`() {
        assertThat(hrDonut(listOf(HeartRateBand(100, 120, null, Duration.ZERO)))).isNull()
    }
}
