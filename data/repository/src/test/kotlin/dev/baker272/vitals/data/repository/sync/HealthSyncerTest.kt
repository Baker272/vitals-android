package dev.baker272.vitals.data.repository.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.rowId
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SourceChanges
import dev.baker272.vitals.core.model.SyncFailure
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.core.testing.FakeHealthSource
import dev.baker272.vitals.core.testing.SyntheticDatasets
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HealthSyncerTest {
    private val db =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VitalsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val today = SyntheticDatasets.DEFAULT_END

    /** Late evening of the last synthetic day, in the dataset's own offset. */
    private val clock = MutableClock(today.atTime(23, 30).toInstant(offset), offset)
    private val fake = FakeHealthSource(SyntheticDatasets.normal())
    private val syncer = HealthSyncer(fake, db, clock)

    @After
    fun close() = db.close()

    private fun at(date: LocalDate, hour: Int, zone: ZoneOffset = offset) = RecordTime(date.atTime(hour, 0).toInstant(zone), zone)

    private suspend fun cached(metric: MetricId, day: LocalDate = today) =
        db.measurementDao().observe(metric.key, day.toEpochDay(), day.toEpochDay()).first()

    private suspend fun total(metric: MetricId, day: LocalDate = today) =
        db.dailyTotalDao().observe(metric.key, day.toEpochDay(), day.toEpochDay()).first().singleOrNull()?.value

    private suspend fun syncState() = db.syncStateDao().get(HealthSyncer.HEALTH_CONNECT)

    @Test
    fun firstSyncReadsTheWindowAndStoresAToken() = runTest {
        val outcome = syncer.sync()

        assertThat(outcome).isInstanceOf(SyncOutcome.Success::class.java)
        assertThat((outcome as SyncOutcome.Success).full).isTrue()
        val expectedSteps = fake.readDailyTotals(MetricId.STEPS, today..today).getValue(today)
        assertThat(total(MetricId.STEPS)).isEqualTo(expectedSteps)
        val expectedRange = fake.readDailyRanges(MetricId.HEART_RATE, today..today).getValue(today)
        val range = db.dailyRangeDao().observe(MetricId.HEART_RATE.key, today.toEpochDay(), today.toEpochDay()).first().single()
        assertThat(range.average).isEqualTo(expectedRange.average)
        assertThat(range.sampleCount).isEqualTo(expectedRange.sampleCount)
        val state = syncState()!!
        assertThat(state.changesToken).isNotNull()
        assertThat(state.tokenScope).isEqualTo(Access(MetricId.entries.toSet(), workouts = true).scope)
        assertThat(state.lastSuccessEpochMs).isEqualTo(clock.instant().toEpochMilli())
        val sleepDay = db.sleepDao().observe(today.toEpochDay(), today.toEpochDay()).first()
        assertThat(sleepDay).hasSize(1)
    }

    @Test
    fun heartRateCachesDailyRangesAndOnlyTheLatestSample() = runTest {
        syncer.sync()

        val allDays = today.minusDays(60).toEpochDay()..today.toEpochDay()
        val heartRateRows = db.measurementDao().observe(MetricId.HEART_RATE.key, allDays.first, allDays.last).first()
        val newest = fake.dataset.measurements
            .filter { it.metric == MetricId.HEART_RATE && it.start.instant.isBefore(clock.instant()) }
            .maxBy { it.start.instant }
        assertThat(heartRateRows.map { it.sourceId }).containsExactly(newest.sourceId)
        val ranges = db.dailyRangeDao().observe(MetricId.HEART_RATE.key, allDays.first, allDays.last).first()
        assertThat(ranges.size).isAtLeast(28)
    }

    @Test
    fun secondSyncUsesTheChangeFeed() = runTest {
        syncer.sync()
        val readsAfterFirst = fake.readCount
        val justNow = RecordTime(clock.instant().plusSeconds(600), offset)
        val late = Measurement("late-hr", MetricId.HEART_RATE, justNow, justNow, 70.0, SyntheticDatasets.WATCH)
        val steps = Measurement("late-steps", MetricId.STEPS, at(today, 22), at(today, 23), 500.0, SyntheticDatasets.WATCH)
        fake.addRecords(measurements = listOf(late, steps))
        clock.advance(Duration.ofMinutes(15))

        val outcome = syncer.sync() as SyncOutcome.Success

        assertThat(outcome.full).isFalse()
        assertThat(outcome.changedRecords).isEqualTo(2)
        assertThat(cached(MetricId.HEART_RATE).map { it.sourceId }).containsExactly("late-hr")
        val range = db.dailyRangeDao().observe(MetricId.HEART_RATE.key, today.toEpochDay(), today.toEpochDay()).first().single()
        assertThat(range.sampleCount).isEqualTo(fake.readDailyRanges(MetricId.HEART_RATE, today..today).getValue(today).sampleCount)
        assertThat(total(MetricId.STEPS)).isEqualTo(fake.readDailyTotals(MetricId.STEPS, today..today).getValue(today))
        // Only daily rollups and the affected days' heart rate series were re-read, never the whole window.
        assertThat(fake.readCount - readsAfterFirst).isLessThan(11)
    }

    @Test
    fun deletionRemovesTheRowAndRefreshesThatDaysTotal() = runTest {
        syncer.sync()
        val day = today.minusDays(5)
        val victim = cached(MetricId.STEPS, day).first()
        val before = total(MetricId.STEPS, day)!!

        fake.deleteRecords(setOf(victim.sourceId))
        syncer.sync()

        assertThat(cached(MetricId.STEPS, day).map { it.sourceId }).doesNotContain(victim.sourceId)
        assertThat(total(MetricId.STEPS, day)).isWithin(1e-6).of(before - victim.value)
    }

    @Test
    fun seriesUpdateReplacesEverySampleRow() = runTest {
        syncer.sync()
        val t = at(today, 20)
        val series = (0 until 3).map { Measurement("series#$it", MetricId.OXYGEN_SATURATION, t, t, 95.0 + it, SyntheticDatasets.WATCH) }
        fake.addRecords(measurements = series)
        syncer.sync()
        fake.addRecords(measurements = listOf(series.first().copy(value = 99.0)))
        syncer.sync()

        assertThat(cached(MetricId.OXYGEN_SATURATION).filter { it.sourceId.startsWith("series#") }.map { it.sourceId to it.value })
            .containsExactly("series#0" to 99.0)
    }

    @Test
    fun expiredTokenFallsBackToAFullResync() = runTest {
        syncer.sync()
        fake.expireTokens()
        clock.advance(Duration.ofMinutes(15))

        val outcome = syncer.sync() as SyncOutcome.Success

        assertThat(outcome.full).isTrue()
        assertThat(syncState()!!.changesToken).isNotNull()
        assertThat(fake.changes(syncState()!!.changesToken!!)).isInstanceOf(SourceChanges.Batch::class.java)
    }

    @Test
    fun revokedMetricIsPurgedAndRegrantReadsItAgain() = runTest {
        syncer.sync()
        assertThat(cached(MetricId.HEART_RATE)).isNotEmpty()
        assertThat(cached(MetricId.STEPS)).isNotEmpty()
        fake.granted = MetricId.entries.toSet() - MetricId.HEART_RATE - MetricId.STEPS - MetricId.SLEEP_DURATION
        fake.workoutAccess = false
        clock.advance(Duration.ofMinutes(15))

        val outcome = syncer.sync() as SyncOutcome.Success

        assertThat(outcome.full).isTrue()
        val allDays = today.minusDays(60).toEpochDay()..today.toEpochDay()
        assertThat(db.measurementDao().observe(MetricId.HEART_RATE.key, allDays.first, allDays.last).first()).isEmpty()
        assertThat(db.dailyRangeDao().observe(MetricId.HEART_RATE.key, allDays.first, allDays.last).first()).isEmpty()
        assertThat(db.measurementDao().observe(MetricId.STEPS.key, allDays.first, allDays.last).first()).isEmpty()
        assertThat(db.dailyTotalDao().observe(MetricId.STEPS.key, allDays.first, allDays.last).first()).isEmpty()
        assertThat(db.sleepDao().observe(allDays.first, allDays.last).first()).isEmpty()
        assertThat(db.workoutDao().observe(allDays.first, allDays.last).first()).isEmpty()
        assertThat(cached(MetricId.RESTING_HEART_RATE, today.minusDays(1))).isNotEmpty()
        assertThat(syncState()!!.tokenScope!!.split(",")).containsNoneOf(MetricId.HEART_RATE.key, HealthSyncer.WORKOUTS_SCOPE)

        fake.granted = MetricId.entries.toSet()
        fake.workoutAccess = true
        clock.advance(Duration.ofMinutes(15))
        syncer.sync()
        assertThat(total(MetricId.STEPS)).isNotNull()
        assertThat(db.workoutDao().observe(allDays.first, allDays.last).first()).isNotEmpty()
    }

    @Test
    fun revokingEverythingClearsTheCacheButKeepsLastUpdated() = runTest {
        syncer.sync()
        val lastSuccess = syncState()!!.lastSuccessEpochMs
        fake.granted = emptySet()
        fake.workoutAccess = false

        assertThat(syncer.sync()).isEqualTo(SyncOutcome.Failure(SyncFailure.PERMISSION_REVOKED))

        assertThat(total(MetricId.STEPS)).isNull()
        val allDays = today.minusDays(60).toEpochDay()..today.toEpochDay()
        assertThat(db.measurementDao().observe(MetricId.RESTING_HEART_RATE.key, allDays.first, allDays.last).first()).isEmpty()
        assertThat(syncState()!!.changesToken).isNull()
        assertThat(syncState()!!.lastSuccessEpochMs).isEqualTo(lastSuccess)
    }

    @Test
    fun permissionRevokedMidSyncKeepsTheLastCommittedState() = runTest {
        syncer.sync()
        val before = syncState()!!
        fake.addRecords(measurements = listOf(Measurement("x", MetricId.STEPS, at(today, 22), at(today, 22), 5.0, SyntheticDatasets.WATCH)))
        val revoking = object : HealthSource by fake {
            override suspend fun changes(token: String): SourceChanges = throw SecurityException("revoked")
        }

        val outcome = HealthSyncer(revoking, db, clock).sync()

        assertThat(outcome).isEqualTo(SyncOutcome.Failure(SyncFailure.PERMISSION_REVOKED))
        assertThat(syncState()).isEqualTo(before)
        assertThat(cached(MetricId.STEPS).map { it.sourceId }).doesNotContain("x")
    }

    @Test
    fun unavailableOrUngrantedSourceFailsCalmly() = runTest {
        fake.granted = emptySet()
        fake.workoutAccess = false
        assertThat(syncer.sync()).isEqualTo(SyncOutcome.Failure(SyncFailure.PERMISSION_REVOKED))
        fake.availability = SourceAvailability.UPDATE_REQUIRED
        assertThat(syncer.sync()).isEqualTo(SyncOutcome.Failure(SyncFailure.SOURCE_UNAVAILABLE))
        assertThat(syncState()).isNull()
    }

    @Test
    fun clockMovedBackForcesAFullResync() = runTest {
        syncer.sync()
        clock.advance(Duration.ofHours(-3))

        val outcome = syncer.sync() as SyncOutcome.Success

        assertThat(outcome.full).isTrue()
    }

    @Test
    fun aFullResyncRunsAgainAfterADay() = runTest {
        syncer.sync()
        clock.advance(Duration.ofHours(23))
        assertThat((syncer.sync() as SyncOutcome.Success).full).isFalse()
        clock.advance(Duration.ofHours(1))
        assertThat((syncer.sync() as SyncOutcome.Success).full).isTrue()
    }

    @Test
    fun travelDayKeepsEachRecordOnItsOwnLocalDay() = runTest {
        syncer.sync()
        // Recorded in Tokyo at 08:00 on the 1st, which is still the 31st at home.
        val tokyo = ZoneOffset.ofHours(9)
        val abroad =
            Measurement(
                "abroad",
                MetricId.STEPS,
                at(today.plusDays(1), 8, tokyo),
                at(today.plusDays(1), 9, tokyo),
                300.0,
                SyntheticDatasets.PHONE
            )
        fake.addRecords(measurements = listOf(abroad))
        syncer.sync()

        assertThat(cached(MetricId.STEPS, today.plusDays(1)).map { it.sourceId }).containsExactly("abroad")
        assertThat(cached(MetricId.STEPS, today).map { it.sourceId }).doesNotContain("abroad")
    }

    @Test
    fun dstDayTotalIsRefreshedForTheShortDay() = runTest {
        // 10 March 2030 is the spring-forward day in New York: 23 hours long.
        val newYork = ZoneId.of("America/New_York")
        val dstDay = LocalDate.of(2030, 3, 10)
        val dstClock = MutableClock(LocalDateTime.of(dstDay, java.time.LocalTime.of(23, 30)).atZone(newYork).toInstant(), newYork)
        val source = FakeHealthSource(SyntheticDatasets.normal(end = dstDay, offset = ZoneOffset.ofHours(-4)))
        val dstSyncer = HealthSyncer(source, db, dstClock)
        dstSyncer.sync()
        val edt = ZoneOffset.ofHours(-4)
        val late = Measurement("late", MetricId.STEPS, at(dstDay, 22, edt), at(dstDay, 23, edt), 250.0, SyntheticDatasets.WATCH)
        source.addRecords(measurements = listOf(late))
        dstClock.advance(Duration.ofMinutes(10))

        dstSyncer.sync()

        assertThat(total(MetricId.STEPS, dstDay)).isEqualTo(source.readDailyTotals(MetricId.STEPS, dstDay..dstDay).getValue(dstDay))
    }

    private val window = today.minusDays(60).toEpochDay()..today.toEpochDay()

    private suspend fun buckets() = db.heartRateHistogramDao().observe(window.first, window.last).first()

    private suspend fun bins(workout: WorkoutSession) =
        db.workoutHeartRateDao().observe(rowId(HealthSyncer.HEALTH_CONNECT, workout.sourceId)).first()

    private fun hrAt(time: Instant, bpm: Double): Measurement {
        val t = RecordTime(time, offset)
        return Measurement("hr-${time.epochSecond}", MetricId.HEART_RATE, t, t, bpm, SyntheticDatasets.WATCH)
    }

    /** Two hours ago plus 15 s, so no synthetic half-hourly reading falls inside a 20 minute workout. */
    private fun offGrid(): Instant = clock.instant().minus(Duration.ofHours(2)).plusSeconds(15)

    private fun workoutAt(start: Instant, minutes: Long) = WorkoutSession(
        sourceId = "hr-workout",
        category = WorkoutCategory.RUNNING,
        sourceExerciseType = 0,
        start = RecordTime(start, offset),
        end = RecordTime(start.plusSeconds(minutes * 60), offset),
        origin = SyntheticDatasets.WATCH
    )

    @Test
    fun fullSyncFillsDailyBucketsAndWorkoutBins() = runTest {
        syncer.sync()

        assertThat(buckets().map { it.localEpochDay }).contains(today.toEpochDay())
        assertThat(buckets().all { it.bucketBpm in 30..225 && it.bucketBpm % 5 == 0 }).isTrue()
        val workout = fake.dataset.workouts.last { it.start.instant.isBefore(clock.instant()) }
        assertThat(bins(workout)).isNotEmpty()
    }

    @Test
    fun workoutResyncedThroughTheChangeFeedKeepsItsBins() = runTest {
        val start = offGrid()
        val workout = workoutAt(start, 20)
        fake.addRecords(measurements = (0 until 20).map { hrAt(start.plusSeconds(it * 60L), 120.0) }, workouts = listOf(workout))
        syncer.sync()
        assertThat(bins(workout)).hasSize(20)

        // The same workout arrives again with a new title and no new heart rate.
        fake.addRecords(workouts = listOf(workout.copy(title = "Edited")))
        clock.advance(Duration.ofMinutes(5))
        assertThat((syncer.sync() as SyncOutcome.Success).full).isFalse()

        assertThat(bins(workout)).hasSize(20)
    }

    @Test
    fun fullResyncRewritesBinsAfterTheWorkoutRowIsReplaced() = runTest {
        val start = offGrid()
        val workout = workoutAt(start, 10)
        fake.addRecords(measurements = (0 until 10).map { hrAt(start.plusSeconds(it * 60L), 130.0) }, workouts = listOf(workout))
        syncer.sync()
        clock.advance(Duration.ofDays(1).plusMinutes(1))

        assertThat((syncer.sync() as SyncOutcome.Success).full).isTrue()

        assertThat(bins(workout).map { it.bpm }.toSet()).containsExactly(130.0)
        assertThat(bins(workout)).hasSize(10)
    }

    @Test
    fun newHeartRateThroughTheChangeFeedRefreshesTodaysBuckets() = runTest {
        syncer.sync()
        val before = buckets().filter { it.localEpochDay == today.toEpochDay() }.sumOf { it.seconds }
        fake.addRecords(measurements = listOf(hrAt(clock.instant().plusSeconds(60), 200.0)))
        clock.advance(Duration.ofMinutes(5))
        syncer.sync()

        val todays = buckets().filter { it.localEpochDay == today.toEpochDay() }
        assertThat(todays.sumOf { it.seconds }).isGreaterThan(before)
        assertThat(todays.map { it.bucketBpm }).contains(200)
    }

    @Test
    fun heartRateRevokePurgesBucketsAndBinsButKeepsWorkouts() = runTest {
        syncer.sync()
        val workout = fake.dataset.workouts.last { it.start.instant.isBefore(clock.instant()) }
        assertThat(bins(workout)).isNotEmpty()
        fake.granted = MetricId.entries.toSet() - MetricId.HEART_RATE
        clock.advance(Duration.ofMinutes(15))

        syncer.sync()

        assertThat(buckets()).isEmpty()
        assertThat(bins(workout)).isEmpty()
        assertThat(db.workoutDao().observe(window.first, window.last).first()).isNotEmpty()
    }

    @Test
    fun exerciseRevokeRemovesBinsWithTheirWorkoutsAndKeepsBuckets() = runTest {
        syncer.sync()
        val workout = fake.dataset.workouts.last { it.start.instant.isBefore(clock.instant()) }
        fake.workoutAccess = false
        clock.advance(Duration.ofMinutes(15))

        syncer.sync()

        assertThat(bins(workout)).isEmpty()
        assertThat(buckets()).isNotEmpty()
    }

    /** A clock tests can move, including backwards. */
    private class MutableClock(private var now: Instant, private val zone: ZoneId) : Clock() {
        fun advance(by: Duration) {
            now = now.plus(by)
        }

        override fun instant(): Instant = now

        override fun getZone(): ZoneId = zone

        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
    }
}
