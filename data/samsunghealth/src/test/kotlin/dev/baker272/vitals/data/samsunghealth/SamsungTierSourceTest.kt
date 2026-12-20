@file:Suppress("MagicNumber") // Synthetic fixture values.

package dev.baker272.vitals.data.samsunghealth

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SourceChanges
import dev.baker272.vitals.data.samsunghealth.mapper.SamsungPoint
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SamsungTierSourceTest {
    private val start = Instant.parse("2030-01-01T00:00:00Z")
    private val end = Instant.parse("2030-01-31T00:00:00Z")

    private class FakeSamsung(
        var availability: SamsungHealthAvailability = SamsungHealthAvailability.AVAILABLE,
        var granted: Set<SamsungDataType> = SamsungDataType.entries.toSet(),
        val points: Map<SamsungDataType, List<SamsungPoint>> = emptyMap(),
        val totals: Map<SamsungDataType, Map<LocalDate, Double?>> = emptyMap()
    ) : SamsungHealthSource {
        val reads = mutableListOf<SamsungDataType>()

        override suspend fun availability() = availability

        override suspend fun grantedTypes() = granted

        override suspend fun requestReadAccess(activity: Activity) = granted

        override suspend fun readPoints(type: SamsungDataType, start: Instant, end: Instant): List<SamsungPoint> {
            reads += type
            return if (type in granted) points[type].orEmpty() else emptyList()
        }

        override suspend fun readDailyTotals(type: SamsungDataType, days: ClosedRange<LocalDate>) = totals[type].orEmpty()
    }

    private fun point(uid: String, at: String, values: Map<String, Any?>) =
        SamsungPoint(uid, "com.sec.android.app.shealth", "WATCH", Instant.parse(at), null, ZoneOffset.UTC, values)

    private fun source(fake: FakeSamsung) = SamsungTierSource(fake) { ZoneId.of("UTC") }

    @Test
    fun `granted types map to the metrics Tier 2 adds`() = runTest {
        val fake = FakeSamsung(granted = setOf(SamsungDataType.SLEEP, SamsungDataType.BODY_COMPOSITION))

        assertThat(source(fake).grantedMetrics()).containsExactly(MetricId.SLEEP_SCORE, MetricId.WEIGHT, MetricId.BODY_FAT)
        assertThat(source(fake).workoutsGranted()).isFalse()
    }

    @Test
    fun `availability follows Samsung Health`() = runTest {
        val fake = FakeSamsung(availability = SamsungHealthAvailability.DISABLED)
        assertThat(source(fake).availability()).isEqualTo(SourceAvailability.UNAVAILABLE)
        fake.availability = SamsungHealthAvailability.UPDATE_REQUIRED
        assertThat(source(fake).availability()).isEqualTo(SourceAvailability.UPDATE_REQUIRED)
    }

    @Test
    fun `body composition splits into weight and body fat by metric`() = runTest {
        val fake = FakeSamsung(
            points = mapOf(
                SamsungDataType.BODY_COMPOSITION to listOf(point("b", "2030-01-05T08:00:00Z", mapOf("weight" to 70f, "body_fat" to 21f)))
            )
        )

        assertThat(source(fake).readMeasurements(MetricId.WEIGHT, start, end).map { it.value }).containsExactly(70.0)
        assertThat(source(fake).readMeasurements(MetricId.BODY_FAT, start, end).map { it.value }).containsExactly(21.0)
    }

    @Test
    fun `readings outside the window are left out`() = runTest {
        val fake = FakeSamsung(
            points = mapOf(
                SamsungDataType.ENERGY_SCORE to listOf(
                    point("in", "2030-01-10T00:00:00Z", mapOf("total_score" to 60)),
                    point("out", "2030-02-10T00:00:00Z", mapOf("total_score" to 61))
                )
            )
        )

        assertThat(source(fake).readMeasurements(MetricId.ENERGY_SCORE, start, end).map { it.sourceId }).containsExactly("in#energy_score")
    }

    @Test
    fun `aggregate-only metrics come as daily totals and never as raw points`() = runTest {
        val day = LocalDate.of(2030, 1, 2)
        val fake = FakeSamsung(totals = mapOf(SamsungDataType.ACTIVITY_SUMMARY to mapOf(day to 1800.0, day.plusDays(1) to null)))
        val tier = source(fake)

        assertThat(tier.readMeasurements(MetricId.ACTIVE_TIME, start, end)).isEmpty()
        assertThat(tier.readDailyTotals(MetricId.ACTIVE_TIME, day..day.plusDays(1))).containsExactly(day, 1800.0)
        assertThat(fake.reads).doesNotContain(SamsungDataType.ACTIVITY_SUMMARY)
    }

    @Test
    fun `metrics Tier 2 does not provide read nothing`() = runTest {
        val fake = FakeSamsung()
        val tier = source(fake)

        assertThat(tier.readMeasurements(MetricId.HEART_RATE, start, end)).isEmpty()
        assertThat(tier.readMeasurements(MetricId.STEPS, start, end)).isEmpty()
        assertThat(tier.readSleepSessions(start, end)).isEmpty()
        assertThat(tier.readWorkouts(start, end)).isEmpty()
        assertThat(fake.reads).isEmpty()
    }

    @Test
    fun `every sync is a time-range read`() = runTest {
        val tier = source(FakeSamsung())

        assertThat(tier.changes(tier.changesToken(setOf(MetricId.ENERGY_SCORE)))).isEqualTo(SourceChanges.TokenExpired)
    }

    @Test
    fun `the no-op source reads nothing`() = runTest {
        val tier = SamsungTierSource(NoOpSamsungHealthSource(SamsungHealthAvailability.DISABLED))

        assertThat(tier.availability()).isEqualTo(SourceAvailability.UNAVAILABLE)
        assertThat(tier.grantedMetrics()).isEmpty()
        assertThat(tier.readMeasurements(MetricId.ENERGY_SCORE, start, end)).isEmpty()
    }
}
