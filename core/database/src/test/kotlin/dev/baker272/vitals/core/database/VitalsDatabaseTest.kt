package dev.baker272.vitals.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.database.entity.DailyHeartRateHistogramEntity
import dev.baker272.vitals.core.database.entity.DailyRangeEntity
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.database.entity.WorkoutHeartRateSampleEntity
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VitalsDatabaseTest {
    private val db =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VitalsDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    @get:Rule
    val migrationHelper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), VitalsDatabase::class.java)

    private val source = "health_connect"
    private val origin = DataOrigin("com.example.synthetic.watch", RecordingMethod.AUTOMATICALLY_RECORDED, DeviceKind.WATCH)
    private val minus5 = ZoneOffset.ofHours(-5)

    private fun at(iso: String, offset: ZoneOffset = minus5) = RecordTime(Instant.parse(iso), offset)

    @After
    fun close() = db.close()

    @Test
    fun exportedSchemaVersionOneOpens() {
        migrationHelper.createDatabase("migration-test", 1).close()
    }

    @Test
    fun migratesOneToTwoKeepingSyncState() {
        migrationHelper.createDatabase("migration-test", 1).use { v1 ->
            v1.execSQL("INSERT INTO sync_state (source, changes_token, last_success_epoch_ms) VALUES ('health_connect', 't', 5)")
        }
        migrationHelper.runMigrationsAndValidate("migration-test", 2, true).use { v2 ->
            v2.query("SELECT changes_token, last_success_epoch_ms, token_scope, last_full_sync_epoch_ms FROM sync_state").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("t")
                assertThat(c.getLong(1)).isEqualTo(5L)
                assertThat(c.isNull(2)).isTrue()
                assertThat(c.isNull(3)).isTrue()
            }
        }
    }

    @Test
    fun deleteRecordRemovesEverySeriesRowAndNothingElse() = runTest {
        val t = at("2030-01-10T12:00:00Z")
        val rows =
            listOf("hr1#0", "hr1#1", "hr1", "hr10#0", "hr1x").map { id ->
                Measurement(id, MetricId.HEART_RATE, t, t, 60.0, origin).toEntity(source)
            }
        db.measurementDao().upsert(rows)
        val day = t.localDate.toEpochDay()
        assertThat(db.measurementDao().daysOfRecord(source, "hr1").map { it.metric to it.localEpochDay })
            .containsExactly(MetricId.HEART_RATE.key to day)

        db.measurementDao().deleteRecord(source, "hr1")
        val left = db.measurementDao().observe(MetricId.HEART_RATE.key, day, day).first().map { it.sourceId }
        assertThat(left).containsExactly("hr10#0", "hr1x")
    }

    @Test
    fun measurementRoundTripsWithOriginAndLocalDay() = runTest {
        // 03:00 UTC on the 11th is the evening of the 10th at UTC-5.
        val reading = Measurement("m1", MetricId.STEPS, at("2030-01-11T03:00:00Z"), at("2030-01-11T03:10:00Z"), 120.0, origin)
        db.measurementDao().upsert(listOf(reading.toEntity(source)))

        val day = LocalDate.of(2030, 1, 10).toEpochDay()
        val rows = db.measurementDao().observe(MetricId.STEPS.key, day, day).first()
        assertThat(rows.map { it.toModel() }).containsExactly(reading)
        assertThat(db.measurementDao().observe(MetricId.STEPS.key, day + 1, day + 1).first()).isEmpty()
    }

    @Test
    fun upsertReplacesAndDeleteRemovesBySourceId() = runTest {
        val t = at("2030-01-10T12:00:00Z")
        val first = Measurement("m1", MetricId.WEIGHT, t, t, 80.0, origin)
        db.measurementDao().upsert(listOf(first.toEntity(source)))
        db.measurementDao().upsert(listOf(first.copy(value = 81.0).toEntity(source)))
        val day = t.localDate.toEpochDay()
        assertThat(db.measurementDao().observe(MetricId.WEIGHT.key, day, day).first().single().value).isEqualTo(81.0)

        db.measurementDao().deleteBySourceIds(source, listOf("m1"))
        assertThat(db.measurementDao().observe(MetricId.WEIGHT.key, day, day).first()).isEmpty()
    }

    @Test
    fun sleepStagesAreReplacedAndCascadeOnDelete() = runTest {
        val session =
            SleepSession(
                sourceId = "s1",
                start = at("2030-01-10T04:00:00Z"),
                end = at("2030-01-10T12:00:00Z"),
                stages =
                    listOf(
                        SleepStage(SleepStageType.LIGHT, at("2030-01-10T04:00:00Z"), at("2030-01-10T08:00:00Z")),
                        SleepStage(SleepStageType.DEEP, at("2030-01-10T08:00:00Z"), at("2030-01-10T12:00:00Z"))
                    ),
                origin = origin
            )
        val (row, stages) = session.toEntities(source)
        db.sleepDao().replace(listOf(row), stages)
        val shorter = session.copy(stages = session.stages.take(1))
        val (row2, stages2) = shorter.toEntities(source)
        db.sleepDao().replace(listOf(row2), stages2)

        val day = LocalDate.of(2030, 1, 10).toEpochDay()
        assertThat(db.sleepDao().observe(day, day).first().map { it.toModel() }).containsExactly(shorter)

        db.sleepDao().deleteBySourceIds(source, listOf("s1"))
        assertThat(db.sleepDao().observe(day, day).first()).isEmpty()
    }

    @Test
    fun dailyTotalsAreKeptPerSource() = runTest {
        val day = LocalDate.of(2030, 1, 10).toEpochDay()
        db.dailyTotalDao().upsert(
            listOf(
                DailyTotalEntity(source, MetricId.STEPS.key, day, 1000.0, updatedEpochMs = 1),
                DailyTotalEntity("samsung_health", MetricId.STEPS.key, day, 1100.0, updatedEpochMs = 1),
                DailyTotalEntity(source, MetricId.STEPS.key, day, 1200.0, updatedEpochMs = 2)
            )
        )
        val rows = db.dailyTotalDao().observe(MetricId.STEPS.key, day, day).first()
        assertThat(rows.map { it.source to it.value }).containsExactly(source to 1200.0, "samsung_health" to 1100.0)
    }

    @Test
    fun dailyRangesReplaceByDayAndLatestReadingIsNewest() = runTest {
        val day = LocalDate.of(2030, 1, 10).toEpochDay()
        val dao = db.dailyRangeDao()
        dao.upsert(listOf(DailyRangeEntity(source, MetricId.HEART_RATE.key, day, 50.0, 120.0, 70.0, 10, updatedEpochMs = 1)))
        dao.deleteRange(source, MetricId.HEART_RATE.key, day, day)
        dao.upsert(listOf(DailyRangeEntity(source, MetricId.HEART_RATE.key, day, 55.0, 125.0, 72.0, 12, updatedEpochMs = 2)))
        assertThat(dao.observe(MetricId.HEART_RATE.key, day, day).first().single().sampleCount).isEqualTo(12)

        val older = Measurement("a", MetricId.HEART_RATE, at("2030-01-10T12:00:00Z"), at("2030-01-10T12:00:00Z"), 60.0, origin)
        val newer = older.copy(sourceId = "b", start = at("2030-01-10T13:00:00Z"), end = at("2030-01-10T13:00:00Z"))
        db.measurementDao().upsert(listOf(older, newer).map { it.toEntity(source) })
        assertThat(db.measurementDao().latest(source, MetricId.HEART_RATE.key)?.sourceId).isEqualTo("b")
        db.measurementDao().deleteMetric(source, MetricId.HEART_RATE.key)
        assertThat(db.measurementDao().latest(source, MetricId.HEART_RATE.key)).isNull()
    }

    @Test
    fun workoutRoundTripsIncludingMissingTotals() = runTest {
        val workout =
            WorkoutSession(
                sourceId = "w1",
                category = WorkoutCategory.RUNNING,
                sourceExerciseType = 56,
                start = at("2030-01-10T23:00:00Z"),
                end = at("2030-01-10T23:40:00Z"),
                origin = origin,
                averageHeartRate = 140.0,
                maxHeartRate = 171.0
            )
        db.workoutDao().upsert(listOf(workout.toEntity(source)))
        val day = LocalDate.of(2030, 1, 10).toEpochDay()
        val loaded = db.workoutDao().observe(day, day).first().single().toModel()
        assertThat(loaded).isEqualTo(workout)
        assertThat(loaded.distanceMeters).isNull()
    }

    @Test
    fun migratesTwoToThreeKeepingSyncStateAndAddingHeartRateTables() {
        migrationHelper.createDatabase("migration-test", 2).use { v2 ->
            v2.execSQL("INSERT INTO sync_state (source, changes_token, last_success_epoch_ms) VALUES ('health_connect', 't', 5)")
        }
        migrationHelper.runMigrationsAndValidate("migration-test", 3, true).use { v3 ->
            v3.query("SELECT changes_token FROM sync_state").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("t")
            }
            v3.query("SELECT COUNT(*) FROM workout_hr_sample").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getInt(0)).isEqualTo(0)
            }
            v3.query("SELECT COUNT(*) FROM daily_hr_histogram").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getInt(0)).isEqualTo(0)
            }
        }
    }

    private suspend fun workoutWithSamples(source: String, sourceId: String): String {
        val workout =
            WorkoutSession(
                sourceId = sourceId,
                category = WorkoutCategory.RUNNING,
                sourceExerciseType = 56,
                start = at("2030-01-10T23:00:00Z"),
                end = at("2030-01-10T23:40:00Z"),
                origin = origin
            )
        val entity = workout.toEntity(source)
        db.workoutDao().upsert(listOf(entity))
        db.workoutHeartRateDao().replace(
            listOf(entity.id),
            listOf(WorkoutHeartRateSampleEntity(entity.id, 0, 101.0), WorkoutHeartRateSampleEntity(entity.id, 10, 102.0))
        )
        return entity.id
    }

    private fun histogram(source: String, day: Long, bucket: Int) = DailyHeartRateHistogramEntity(source, day, bucket, 60)

    @Test
    fun workoutHeartRateIsReplacedAndCascadesWithItsWorkout() = runTest {
        val id = workoutWithSamples(source, "w1")
        db.workoutHeartRateDao().replace(listOf(id), listOf(WorkoutHeartRateSampleEntity(id, 20, 103.0)))
        assertThat(db.workoutHeartRateDao().observe(id).first().map { it.offsetSeconds }).containsExactly(20)
        val startMs = Instant.parse("2030-01-10T23:00:00Z").toEpochMilli()
        assertThat(db.workoutDao().startingIn(source, startMs, startMs + 1).map { it.id }).containsExactly(id)
        assertThat(db.workoutDao().startingIn(source, startMs + 1, Long.MAX_VALUE)).isEmpty()
        db.workoutDao().deleteAll(source)
        assertThat(db.workoutHeartRateDao().observe(id).first()).isEmpty()
    }

    @Test
    fun heartRateRevokePurgesOnlyThatSourceAndKeepsWorkouts() = runTest {
        val own = workoutWithSamples(source, "w1")
        val other = workoutWithSamples("other_source", "w2")
        db.heartRateHistogramDao().upsert(listOf(histogram(source, 10, 100), histogram("other_source", 10, 100)))

        db.workoutHeartRateDao().deleteAll(source)
        db.heartRateHistogramDao().deleteAll(source)

        assertThat(db.workoutHeartRateDao().observe(own).first()).isEmpty()
        assertThat(db.workoutHeartRateDao().observe(other).first()).hasSize(2)
        assertThat(db.heartRateHistogramDao().observe(0, 20).first().map { it.source }).containsExactly("other_source")
        assertThat(db.workoutDao().observe(0, Long.MAX_VALUE).first()).hasSize(2)
    }

    @Test
    fun histogramReplaceOnlyTouchesItsDaysAndSource() = runTest {
        db.heartRateHistogramDao().upsert(
            listOf(histogram(source, 9, 100), histogram(source, 10, 100), histogram("other_source", 10, 100))
        )
        db.heartRateHistogramDao().replace(source, 10, 10, listOf(histogram(source, 10, 120)))
        val rows = db.heartRateHistogramDao().observe(0, 20).first()
        assertThat(rows.map { Triple(it.source, it.localEpochDay, it.bucketBpm) }).containsExactly(
            Triple(source, 9L, 100),
            Triple(source, 10L, 120),
            Triple("other_source", 10L, 100)
        )
    }

    @Test
    fun clearAllTablesEmptiesBothHeartRateTables() = runTest {
        val id = workoutWithSamples(source, "w1")
        db.heartRateHistogramDao().upsert(listOf(histogram(source, 10, 100)))
        db.clearAllTables()
        assertThat(db.workoutHeartRateDao().observe(id).first()).isEmpty()
        assertThat(db.heartRateHistogramDao().observe(0, 20).first()).isEmpty()
    }
}
