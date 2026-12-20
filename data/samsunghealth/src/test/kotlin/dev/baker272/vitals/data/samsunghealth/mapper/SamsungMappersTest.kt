@file:Suppress("MagicNumber", "LongParameterList") // Synthetic fixture values and a fixture builder with defaults.

package dev.baker272.vitals.data.samsunghealth.mapper

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.MetricId
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Test

class SamsungMappersTest {
    private val mappers = SamsungMappers(ZoneId.of("America/New_York"))
    private val offset = ZoneOffset.ofHours(-5)

    private fun point(
        uid: String,
        values: Map<String, Any?>,
        start: String = "2030-01-10T04:00:00Z",
        end: String? = null,
        group: String? = "WATCH",
        zone: ZoneOffset? = offset
    ) = SamsungPoint(uid, "com.sec.android.app.shealth", group, Instant.parse(start), end?.let(Instant::parse), zone, values)

    @Test
    fun `energy score maps to one reading on its day`() {
        val m = mappers.energyScores(listOf(point("e1", mapOf("total_score" to 71))))

        assertThat(m).hasSize(1)
        assertThat(m[0].metric).isEqualTo(MetricId.ENERGY_SCORE)
        assertThat(m[0].value).isEqualTo(71.0)
        assertThat(m[0].sourceId).isEqualTo("e1#energy_score")
        assertThat(m[0].start.localDate).isEqualTo(LocalDate.of(2030, 1, 9))
    }

    @Test
    fun `sleep score lands on the day the owner woke up`() {
        val m = mappers.sleepScores(
            listOf(point("s1", mapOf("sleep_score" to 80), start = "2030-01-10T03:30:00Z", end = "2030-01-10T12:00:00Z"))
        )

        assertThat(m.single().start.localDate).isEqualTo(LocalDate.of(2030, 1, 10))
        assertThat(m.single().metric).isEqualTo(MetricId.SLEEP_SCORE)
    }

    @Test
    fun `missing or out of range fields are skipped, never zero`() {
        val points = listOf(
            point("a", emptyMap()),
            point("b", mapOf("total_score" to null)),
            point("c", mapOf("total_score" to 140)),
            point("d", mapOf("total_score" to Double.NaN))
        )

        assertThat(mappers.energyScores(points)).isEmpty()
        assertThat(mappers.skinTemperatures(listOf(point("t", mapOf("temperature" to 3.0f))))).isEmpty()
    }

    @Test
    fun `skin temperature keeps the measured Celsius value and its interval`() {
        val m = mappers.skinTemperatures(
            listOf(point("t1", mapOf("temperature" to 33.25f), start = "2030-01-10T06:00:00Z", end = "2030-01-10T06:10:00Z"))
        ).single()

        assertThat(m.metric).isEqualTo(MetricId.SKIN_TEMPERATURE)
        assertThat(m.value).isWithin(1e-6).of(33.25)
        assertThat(m.end.instant).isEqualTo(Instant.parse("2030-01-10T06:10:00Z"))
    }

    @Test
    fun `body composition yields only weight and body fat`() {
        val m = mappers.bodyComposition(
            listOf(
                point(
                    "b1",
                    mapOf("weight" to 70.5f, "body_fat" to 20.0f, "skeletal_muscle" to 30.0f, "basal_metabolic_rate" to 1500)
                )
            )
        )

        assertThat(m.map { it.metric }).containsExactly(MetricId.WEIGHT, MetricId.BODY_FAT)
        assertThat(m.map { it.sourceId }).containsExactly("b1#weight", "b1#body_fat")
    }

    @Test
    fun `origin is Samsung Health with the device kind only`() {
        val watch = mappers.energyScores(listOf(point("w", mapOf("total_score" to 50)))).single().origin
        val phone = mappers.energyScores(listOf(point("p", mapOf("total_score" to 50), group = "MOBILE"))).single().origin

        assertThat(watch.packageName).isEqualTo("com.sec.android.app.shealth")
        assertThat(watch.deviceKind).isEqualTo(DeviceKind.WATCH)
        assertThat(phone.deviceKind).isEqualTo(DeviceKind.PHONE)
        assertThat(SamsungMappers.deviceKind("ACCESSORY")).isEqualTo(DeviceKind.UNKNOWN)
    }

    @Test
    fun `a point without an offset uses the owner's zone at that instant`() {
        val summer = mappers.energyScores(
            listOf(point("z", mapOf("total_score" to 60), start = "2030-07-01T12:00:00Z", zone = null))
        ).single()

        assertThat(summer.start.zoneOffset).isEqualTo(ZoneOffset.ofHours(-4))
    }

    @Test
    fun `daily totals drop missing and invalid days`() {
        val day = LocalDate.of(2030, 1, 1)
        val clean = cleanDailyTotals(mapOf(day to 12.0, day.plusDays(1) to null, day.plusDays(2) to -1.0, day.plusDays(3) to 0.0))

        assertThat(clean).containsExactly(day, 12.0, day.plusDays(3), 0.0)
    }
}
