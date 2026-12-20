package dev.baker272.vitals.core.common

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.core.model.RecordingMethod
import org.junit.jupiter.api.Test

class ValueTextTest {
    private val us = ValueText(UnitSystem.US)
    private val metric = ValueText(UnitSystem.METRIC)

    @Test
    fun `counts are grouped`() {
        assertThat(us.format(MetricUnit.COUNT, 8412.0).text).isEqualTo("8,412")
    }

    @Test
    fun `distance converts to miles or kilometers`() {
        assertThat(us.format(MetricUnit.METERS, 8046.72).text).isEqualTo("5.00 mi")
        assertThat(metric.format(MetricUnit.METERS, 8046.72).text).isEqualTo("8.05 km")
        assertThat(us.format(MetricUnit.METERS, 1609.344).spoken).isEqualTo("1.00 miles")
    }

    @Test
    fun `pace reads as minutes and seconds per mile or kilometer`() {
        assertThat(us.pace(2.0).text).isEqualTo("13:25 /mi")
        assertThat(metric.pace(2.0).text).isEqualTo("8:20 /km")
        assertThat(metric.pace(2.0).spoken).isEqualTo("8:20 minutes per kilometer")
        assertThat(metric.pace(1000.0 / 65.0).number).isEqualTo("1:05")
    }

    @Test
    fun `speed converts to miles or kilometers per hour`() {
        assertThat(us.speed(5.0).text).isEqualTo("11.2 mph")
        assertThat(metric.speed(5.0).text).isEqualTo("18.0 km/h")
    }

    @Test
    fun `weight converts to pounds or kilograms`() {
        assertThat(us.format(MetricUnit.KILOGRAMS, 80.0).text).isEqualTo("176.4 lb")
        assertThat(metric.format(MetricUnit.KILOGRAMS, 80.0).text).isEqualTo("80.0 kg")
    }

    @Test
    fun `sleep seconds read as hours and minutes`() {
        val value = us.format(MetricUnit.SECONDS, 462 * 60.0)
        assertThat(value.text).isEqualTo("7 h 42 min")
        assertThat(value.spoken).isEqualTo("7 hours 42 minutes")
    }

    @Test
    fun `heart rate and oxygen carry readable units`() {
        assertThat(us.format(MetricUnit.BEATS_PER_MINUTE, 61.4).text).isEqualTo("61 bpm")
        assertThat(us.format(MetricUnit.PERCENT, 96.0).spoken).isEqualTo("96 percent")
    }

    @Test
    fun `temperature change is signed`() {
        assertThat(metric.format(MetricUnit.DEGREES_CELSIUS_DELTA, 0.3).text).isEqualTo("+0.3 °C")
        assertThat(metric.format(MetricUnit.DEGREES_CELSIUS_DELTA, -0.3).text).isEqualTo("-0.3 °C")
    }

    @Test
    fun `absolute temperature converts with the offset and a change converts without it`() {
        assertThat(us.format(MetricUnit.DEGREES_CELSIUS, 33.5).text).isEqualTo("92.3 °F")
        assertThat(metric.format(MetricUnit.DEGREES_CELSIUS, 33.5).text).isEqualTo("33.5 °C")
        assertThat(us.format(MetricUnit.DEGREES_CELSIUS_DELTA, 0.5).text).isEqualTo("+0.9 °F")
    }

    @Test
    fun `scores are whole numbers with no unit`() {
        assertThat(us.format(MetricUnit.SCORE, 72.4).text).isEqualTo("72")
    }

    @Test
    fun `origin names Samsung Health and never the watch`() {
        val samsung = DataOrigin(OriginText.SAMSUNG_HEALTH_PACKAGE, RecordingMethod.AUTOMATICALLY_RECORDED)
        val other = DataOrigin("com.example.synthetic.app", RecordingMethod.MANUAL_ENTRY)
        assertThat(OriginText.describe(samsung)).isEqualTo("Samsung Health, recorded automatically")
        assertThat(OriginText.describe(other)).isEqualTo("another app, entered by hand")
        assertThat(OriginText.describeAll(listOf(samsung, samsung, other))).isEqualTo(
            "Samsung Health, recorded automatically; another app, entered by hand"
        )
        assertThat(OriginText.describeAll(emptyList())).isNull()
    }

    @Test
    fun `origin names the phone's own step counter whatever the suffix`() {
        val phone = DataOrigin("${OriginText.PHONE_PACKAGE_PREFIX}.synthetic1", RecordingMethod.AUTOMATICALLY_RECORDED)
        val lookalike = DataOrigin("com.android.healthconnectphone.synthetic1", RecordingMethod.AUTOMATICALLY_RECORDED)
        assertThat(OriginText.describe(phone)).isEqualTo("this phone, recorded automatically")
        assertThat(OriginText.describe(lookalike)).isEqualTo("another app, recorded automatically")
    }
}
