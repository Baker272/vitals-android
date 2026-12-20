package dev.baker272.vitals.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.entity.DailyHeartRateHistogramEntity
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DiagnosticsSubject
import dev.baker272.vitals.core.model.HeartRateBucket
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SyncFailure
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.testing.FakeHealthSource
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.SyncRunner
import java.time.Clock
import java.time.Duration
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

    private fun List<RecordDiagnostics>.of(metric: MetricId) = single { it.subject == DiagnosticsSubject.Metric(metric) }

    @Test
    fun diagnosticsBeforeAnySyncShowNoDataAndNoWriters() = runTest {
        val rows = repository.observeDiagnostics().first()

        assertThat(rows.map { it.subject }.last()).isEqualTo(DiagnosticsSubject.Exercise)
        assertThat(rows.map { it.daysWithData30d }.toSet()).containsExactly(0)
        assertThat(rows.flatMap { it.origins }).isEmpty()
        assertThat(rows.mapNotNull { it.newestRecord }).isEmpty()
    }

    @Test
    fun diagnosticsAfterSyncCountDaysAndNameWriters() = runTest {
        repository.requestSync()

        val rows = repository.observeDiagnostics().first()

        val sleep = rows.of(MetricId.SLEEP_DURATION)
        assertThat(sleep.availability.name).isEqualTo("AVAILABLE")
        assertThat(sleep.daysWithData30d).isIn(1..RecordDiagnostics.DIAGNOSTICS_WINDOW_DAYS)
        assertThat(sleep.newestRecord).isNotNull()
        assertThat(sleep.origins).isNotEmpty()
        val steps = rows.of(MetricId.STEPS)
        assertThat(steps.daysWithData30d).isIn(1..RecordDiagnostics.DIAGNOSTICS_WINDOW_DAYS)
        assertThat(steps.origins.map { it.packageName }).containsNoDuplicates()
        // Heart rate is cached as daily ranges, so its days count even though raw samples are not kept.
        assertThat(rows.of(MetricId.HEART_RATE).daysWithData30d).isGreaterThan(0)
        assertThat(rows.last().subject).isEqualTo(DiagnosticsSubject.Exercise)
    }

    @Test
    fun diagnosticsReportRevokedPermissionAfterTheNextSync() = runTest {
        repository.requestSync()
        fake.granted = fake.granted - MetricId.WEIGHT
        repository.requestSync()

        val weight = repository.observeDiagnostics().first().of(MetricId.WEIGHT)

        assertThat(weight.availability.name).isEqualTo("PERMISSION_MISSING")
        assertThat(weight.daysWithData30d).isEqualTo(0)
        assertThat(weight.origins).isEmpty()
    }

    @Test
    fun diagnosticsReportRevokedWorkoutPermissionAfterTheNextSync() = runTest {
        repository.requestSync()
        assertThat(repository.observeDiagnostics().first().last().availability.name).isEqualTo("AVAILABLE")

        fake.workoutAccess = false
        repository.requestSync()

        val exercise = repository.observeDiagnostics().first().last()
        assertThat(exercise.subject).isEqualTo(DiagnosticsSubject.Exercise)
        assertThat(exercise.availability.name).isEqualTo("PERMISSION_MISSING")
        assertThat(exercise.daysWithData30d).isEqualTo(0)
        assertThat(repository.observeWorkoutsAllowed().first()).isFalse()
    }

    @Test
    fun workoutsAreAllowedUntilAnAccessCheckSaysOtherwise() = runTest {
        assertThat(repository.observeWorkoutsAllowed().first()).isTrue()
        repository.requestSync()
        assertThat(repository.observeWorkoutsAllowed().first()).isTrue()
    }

    @Test
    fun heartRateBucketsPreferHealthConnectPerDayAndBandsFollowMaxHeartRate() = runTest {
        val hc = HealthSyncer.HEALTH_CONNECT
        val samsung = RoomHealthRepository.SAMSUNG_HEALTH
        val day = today.minusDays(2)
        db.heartRateHistogramDao().upsert(
            listOf(
                DailyHeartRateHistogramEntity(hc, day.toEpochDay(), 100, 300),
                DailyHeartRateHistogramEntity(samsung, day.toEpochDay(), 150, 999),
                DailyHeartRateHistogramEntity(samsung, today.toEpochDay(), 60, 120)
            )
        )

        val buckets = repository.observeHeartRateBuckets(week).first()
        assertThat(buckets.getValue(day)).containsExactly(HeartRateBucket(100, 300))
        assertThat(buckets.getValue(today)).containsExactly(HeartRateBucket(60, 120))

        val plain = repository.observeDailyHeartRateBands(day, maxHeartRate = null).first()
        assertThat(plain.all { it.zone == null }).isTrue()
        val zoned = repository.observeDailyHeartRateBands(day, maxHeartRate = 180.0).first()
        assertThat(zoned.single { it.time.seconds == 300L }.zone).isEqualTo(1)
        assertThat(repository.observeDailyHeartRateBands(today.minusDays(5), 180.0).first()).isEmpty()
    }

    @Test
    fun workoutHeartRateComesFromTheWorkoutsOwnRows() = runTest {
        repository.requestSync()
        val workout = repository.observeWorkouts(today.minusDays(29)..today).first().first()
        val points = repository.observeWorkoutHeartRate(workout.sourceId).first()
        assertThat(points).isNotEmpty()
        assertThat(points.map { it.offset }).isInOrder()
        assertThat(points.all { it.offset < Duration.between(workout.start.instant, workout.end.instant) }).isTrue()
        assertThat(repository.observeWorkoutHeartRate("no-such-workout").first()).isEmpty()
    }
}
