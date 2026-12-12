package dev.baker272.vitals.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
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
}
