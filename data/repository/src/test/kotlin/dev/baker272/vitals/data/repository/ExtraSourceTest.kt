@file:Suppress("MagicNumber") // Synthetic fixture values.

package dev.baker272.vitals.data.repository

import android.app.Activity
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.testing.FakeHealthSource
import dev.baker272.vitals.core.testing.SyntheticDataset
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.data.repository.sync.ExtraSource
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.SyncRunner
import dev.baker272.vitals.data.samsunghealth.SamsungDataType
import dev.baker272.vitals.data.samsunghealth.SamsungHealthAvailability
import dev.baker272.vitals.data.samsunghealth.SamsungHealthSource
import dev.baker272.vitals.data.samsunghealth.SamsungTierSource
import dev.baker272.vitals.data.samsunghealth.mapper.SamsungPoint
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Health Connect plus Samsung Health (Tier 2) as an extra source, with synthetic data only. */
@RunWith(AndroidJUnit4::class)
class ExtraSourceTest {
    private val db =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VitalsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val today = SyntheticDatasets.DEFAULT_END
    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val now: Instant = today.atTime(23, 30).toInstant(offset)
    private val clock = Clock.fixed(now, offset)
    private val week = today.minusDays(6)..today
    private val samsungOrigin = DataOrigin("com.sec.android.app.shealth", RecordingMethod.UNKNOWN, DeviceKind.WATCH)

    @After
    fun close() = db.close()

    private fun at(day: LocalDate) = RecordTime(day.atTime(LocalTime.of(8, 0)).toInstant(offset), offset)

    private fun weight(id: String, day: LocalDate, kg: Double, origin: DataOrigin) =
        Measurement(id, MetricId.WEIGHT, at(day), at(day), kg, origin)

    private fun dataset(vararg m: Measurement) = SyntheticDataset("custom", m.toList(), emptyList(), emptyList())

    private fun setUp(main: FakeHealthSource, extra: FakeHealthSource): Pair<SyncRunner, RoomHealthRepository> {
        val runner =
            SyncRunner(
                main,
                HealthSyncer(main, db, clock),
                listOf(ExtraSource(extra, HealthSyncer(extra, db, clock, sourceKey = SamsungTierSource.SOURCE_KEY)))
            )
        return runner to RoomHealthRepository(db, runner, scheduler = { runner.run() }, clock = clock)
    }

    @Test
    fun eachDayShowsHealthConnectFirstAndSamsungWhereHealthConnectHasNothing() = runTest {
        val shared = today.minusDays(1)
        val samsungOnly = today.minusDays(3)
        val main = FakeHealthSource(dataset(weight("hc-1", shared, 70.0, SyntheticDatasets.SCALE)))
        val extra = FakeHealthSource(
            dataset(weight("sh-1", shared, 70.0, samsungOrigin), weight("sh-2", samsungOnly, 71.0, samsungOrigin))
        )
        val (_, repository) = setUp(main, extra)
        repository.requestSync()

        val readings = repository.observeMeasurements(MetricId.WEIGHT, week).first()

        assertThat(readings.map { it.sourceId }).containsExactly("sh-2", "hc-1").inOrder()
        assertThat(readings.first().origin.packageName).isEqualTo("com.sec.android.app.shealth")
    }

    @Test
    fun sourceOrderIsExplicitPerMetric() {
        val hc = HealthSyncer.HEALTH_CONNECT
        val samsung = RoomHealthRepository.SAMSUNG_HEALTH

        assertThat(RoomHealthRepository.defaultSourceOrder(MetricId.WEIGHT)).containsExactly(hc, samsung).inOrder()
        assertThat(RoomHealthRepository.defaultSourceOrder(MetricId.BODY_FAT)).containsExactly(hc, samsung).inOrder()
        assertThat(RoomHealthRepository.defaultSourceOrder(MetricId.STEPS)).containsExactly(hc, samsung).inOrder()
        listOf(MetricId.ENERGY_SCORE, MetricId.SLEEP_SCORE, MetricId.SKIN_TEMPERATURE, MetricId.ACTIVE_TIME).forEach {
            assertThat(RoomHealthRepository.defaultSourceOrder(it)).containsExactly(samsung)
        }
    }

    @Test
    fun aFailingExtraSourceNeverFailsTheRunOrHidesHealthConnectData() = runTest {
        val main = FakeHealthSource(SyntheticDatasets.normal())
        val broken = object : SamsungHealthSource by FailingSamsung() {}
        val tier = SamsungTierSource(broken) { ZoneId.of("UTC") }
        val runner =
            SyncRunner(
                main,
                HealthSyncer(main, db, clock),
                listOf(ExtraSource(tier, HealthSyncer(tier, db, clock, sourceKey = SamsungTierSource.SOURCE_KEY)))
            )
        val repository = RoomHealthRepository(db, runner, scheduler = { runner.run() }, clock = clock)

        repository.requestSync()

        assertThat(repository.syncStatus.first()).isInstanceOf(SyncStatus.Idle::class.java)
        assertThat(repository.observeMeasurements(MetricId.OXYGEN_SATURATION, week).first()).isNotEmpty()
    }

    @Test
    fun grantedMetricsJoinTheExtraSource() = runTest {
        val main = FakeHealthSource(SyntheticDatasets.empty(), granted = setOf(MetricId.STEPS))
        val extra = FakeHealthSource(SyntheticDatasets.empty(), granted = setOf(MetricId.ENERGY_SCORE))
        val (runner, _) = setUp(main, extra)

        runner.refreshAccess()

        assertThat(runner.granted.value).containsExactly(MetricId.STEPS, MetricId.ENERGY_SCORE)
    }

    @Test
    fun revokingEachSamsungTypePurgesOnlyItsMetrics() = runTest {
        for (revoked in SamsungDataType.entries) {
            db.clearAllTables()
            val samsung = ScriptedSamsung(today, offset)
            val tier = SamsungTierSource(samsung) { offset }
            val syncer = HealthSyncer(tier, db, clock, sourceKey = SamsungTierSource.SOURCE_KEY)
            syncer.sync()
            samsung.granted = SamsungDataType.entries.toSet() - revoked
            syncer.sync()

            val left = db.measurementDao().observeMetricsWithData().first() + db.dailyTotalDao().observeMetricsWithData().first()
            val gone = SamsungTierSource.METRIC_TYPES.filterValues { it == revoked }.keys.map { it.key }
            val kept = SamsungTierSource.METRIC_TYPES.filterValues { it != revoked }.keys.map { it.key }
            assertThat(left).containsNoneIn(gone)
            assertThat(left).containsAtLeastElementsIn(kept)
        }
    }

    /** A Samsung source whose every call fails, as when Samsung Health is unreachable. */
    private class FailingSamsung : SamsungHealthSource {
        override suspend fun availability() = SamsungHealthAvailability.AVAILABLE

        override suspend fun grantedTypes(): Set<SamsungDataType> = SamsungDataType.entries.toSet()

        override suspend fun requestReadAccess(activity: Activity): Set<SamsungDataType> = error("unreachable")

        override suspend fun readPoints(type: SamsungDataType, start: Instant, end: Instant): List<SamsungPoint> = error("unreachable")

        override suspend fun readDailyTotals(type: SamsungDataType, days: ClosedRange<LocalDate>): Map<LocalDate, Double?> =
            error("unreachable")
    }

    /** One synthetic point per type on the day before [today], plus daily totals, for all granted types. */
    private class ScriptedSamsung(private val today: LocalDate, private val offset: java.time.ZoneOffset) : SamsungHealthSource {
        var granted: Set<SamsungDataType> = SamsungDataType.entries.toSet()

        override suspend fun availability() = SamsungHealthAvailability.AVAILABLE

        override suspend fun grantedTypes() = granted

        override suspend fun requestReadAccess(activity: Activity) = granted

        override suspend fun readPoints(type: SamsungDataType, start: Instant, end: Instant): List<SamsungPoint> {
            if (type !in granted) return emptyList()
            val at = today.minusDays(1).atTime(7, 0).toInstant(offset)
            val values =
                when (type) {
                    SamsungDataType.ENERGY_SCORE -> mapOf("total_score" to 70)
                    SamsungDataType.SLEEP -> mapOf("sleep_score" to 80)
                    SamsungDataType.SKIN_TEMPERATURE -> mapOf("temperature" to 33.0f)
                    SamsungDataType.BODY_COMPOSITION -> mapOf("weight" to 70.0f, "body_fat" to 20.0f)
                    else -> emptyMap()
                }
            return listOf(SamsungPoint("p-$type", "com.sec.android.app.shealth", "WATCH", at, at, offset, values))
        }

        override suspend fun readDailyTotals(type: SamsungDataType, days: ClosedRange<LocalDate>): Map<LocalDate, Double?> =
            if (type in granted) mapOf(today.minusDays(1) to 10.0) else emptyMap()
    }
}
