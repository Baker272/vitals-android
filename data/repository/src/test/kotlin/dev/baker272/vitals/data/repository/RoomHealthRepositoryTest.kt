package dev.baker272.vitals.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SyncFailure
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.testing.FakeHealthSource
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.SyncRunner
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomHealthRepositoryTest {
    private val db =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VitalsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val today = SyntheticDatasets.DEFAULT_END
    private val now: Instant = today.atTime(23, 30).toInstant(SyntheticDatasets.DEFAULT_OFFSET)
    private val clock = Clock.fixed(now, SyntheticDatasets.DEFAULT_OFFSET)
    private val fake = FakeHealthSource(SyntheticDatasets.normal())
    private val runner = SyncRunner(fake, HealthSyncer(fake, db, clock))
    private val repository = RoomHealthRepository(db, runner, scheduler = { runner.run() })
    private val week = today.minusDays(6)..today

    @After
    fun close() = db.close()

    private fun DailyValue.present() = this as DailyValue.Present

    @Test
    fun seriesComeFromTheRightRollup() = runTest {
        repository.requestSync()

        val steps = repository.observeDailySeries(MetricId.STEPS, week).first()
        assertThat(steps.days.last().present().value).isEqualTo(fake.readDailyTotals(MetricId.STEPS, today..today).getValue(today))

        val heartRate = repository.observeDailySeries(MetricId.HEART_RATE, week).first().days.last().present()
        val range = fake.readDailyRanges(MetricId.HEART_RATE, today..today).getValue(today)
        assertThat(listOf(heartRate.min, heartRate.max, heartRate.value)).containsExactly(range.min, range.max, range.average).inOrder()

        val sleep = repository.observeDailySeries(MetricId.SLEEP_DURATION, week).first()
        assertThat(sleep.days.all { it is DailyValue.Present }).isTrue()

        val weight = repository.observeDailySeries(MetricId.WEIGHT, week).first()
        assertThat(weight.days.count { it is DailyValue.Missing }).isGreaterThan(0)
        assertThat(repository.observeWorkouts(week).first()).isNotEmpty()
    }

    @Test
    fun availabilityReflectsAccessAndData() = runTest {
        fake.granted = MetricId.entries.toSet() - MetricId.WEIGHT
        repository.requestSync()

        val availability = repository.observeAvailability().first()

        assertThat(availability[MetricId.STEPS]).isEqualTo(MetricAvailability.AVAILABLE)
        assertThat(availability[MetricId.WEIGHT]).isEqualTo(MetricAvailability.PERMISSION_MISSING)
        assertThat(availability[MetricId.VO2_MAX]).isEqualTo(MetricAvailability.NO_DATA)
    }

    @Test
    fun unavailableSourceMarksMetricsWithoutCacheUnsupported() = runTest {
        fake.availability = SourceAvailability.UNAVAILABLE
        repository.requestSync()

        assertThat(repository.observeAvailability().first().values.toSet()).containsExactly(MetricAvailability.UNSUPPORTED)
    }

    @Test
    fun failedSyncKeepsCachedDataAndLastUpdated() = runTest {
        assertThat(repository.syncStatus.first()).isEqualTo(SyncStatus.Idle(null))
        repository.requestSync()
        assertThat(repository.syncStatus.first()).isEqualTo(SyncStatus.Idle(now))
        val before = repository.observeDailySeries(MetricId.STEPS, week).first()

        fake.availability = SourceAvailability.UPDATE_REQUIRED
        repository.requestSync()

        assertThat(repository.syncStatus.first()).isEqualTo(SyncStatus.Failed(now, SyncFailure.SOURCE_UNAVAILABLE))
        assertThat(repository.observeDailySeries(MetricId.STEPS, week).first()).isEqualTo(before)
    }

    @Test
    fun preferredSourceWinsWhenTwoHoldADailyTotal() = runTest {
        val day = today.toEpochDay()
        db.dailyTotalDao().upsert(
            listOf(
                DailyTotalEntity("another_source", MetricId.STEPS.key, day, 1.0, updatedEpochMs = 0),
                DailyTotalEntity(HealthSyncer.HEALTH_CONNECT, MetricId.STEPS.key, day, 2.0, updatedEpochMs = 0)
            )
        )

        val value = repository.observeDailySeries(MetricId.STEPS, today..today).first().days.single().present().value

        assertThat(value).isEqualTo(2.0)
    }
}
