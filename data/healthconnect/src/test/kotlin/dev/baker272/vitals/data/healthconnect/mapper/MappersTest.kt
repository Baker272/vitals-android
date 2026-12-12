@file:Suppress("MagicNumber") // Synthetic fixture values.

package dev.baker272.vitals.data.healthconnect.mapper

import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Pressure
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordingMethod
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.core.model.WorkoutCategory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Test

class MappersTest {
    private val offset = ZoneOffset.ofHours(-5)
    private val t0 = Instant.parse("2030-01-11T03:00:00Z")
    private val t1 = Instant.parse("2030-01-11T03:10:00Z")
    private val watch = Metadata.autoRecordedWithId("r1", Device(type = Device.TYPE_WATCH))

    @Test
    fun stepsKeepIntervalOriginAndLocalDay() {
        val reading = StepsRecord(t0, offset, t1, offset, 120, watch).toMeasurements().single()
        assertThat(reading.metric).isEqualTo(MetricId.STEPS)
        assertThat(reading.value).isEqualTo(120.0)
        assertThat(reading.sourceId).isEqualTo("r1")
        assertThat(reading.start.localDate).isEqualTo(LocalDate.of(2030, 1, 10))
        assertThat(reading.origin.deviceKind).isEqualTo(DeviceKind.WATCH)
        assertThat(reading.origin.recordingMethod).isEqualTo(RecordingMethod.AUTOMATICALLY_RECORDED)
    }

    @Test
    fun distanceAndWeightUseMetricUnits() {
        assertThat(DistanceRecord(t0, offset, t1, offset, Length.kilometers(1.5), watch).toMeasurements().single().value)
            .isWithin(1e-9).of(1500.0)
        assertThat(WeightRecord(t0, offset, Mass.pounds(176.0), watch).toMeasurements().single().value)
            .isWithin(1e-6).of(79.83225712)
    }

    @Test
    fun oxygenSaturationStaysOnZeroToHundredScale() {
        val reading = OxygenSaturationRecord(t0, offset, Percentage(97.0), watch).toMeasurements().single()
        assertThat(reading.metric).isEqualTo(MetricId.OXYGEN_SATURATION)
        assertThat(reading.value).isEqualTo(97.0)
    }

    @Test
    fun bodyFatStaysOnZeroToHundredScale() {
        val reading = BodyFatRecord(t0, offset, Percentage(21.5), watch).toMeasurements().single()
        assertThat(reading.metric).isEqualTo(MetricId.BODY_FAT)
        assertThat(reading.value).isEqualTo(21.5)
    }

    @Test
    fun heartRateSamplesBecomeOneReadingEachWithPrefixedIds() {
        val record =
            HeartRateRecord(
                t0,
                offset,
                t1,
                offset,
                listOf(HeartRateRecord.Sample(t0, 61), HeartRateRecord.Sample(t1, 64)),
                watch
            )
        val readings = record.toMeasurements()
        assertThat(readings.map { it.sourceId }).containsExactly("r1#0", "r1#1").inOrder()
        assertThat(readings.map { it.value }).containsExactly(61.0, 64.0).inOrder()
        assertThat(readings.all { it.start == it.end }).isTrue()
    }

    @Test
    fun restingHeartRateAndBloodPressure() {
        assertThat(RestingHeartRateRecord(t0, offset, 58, watch).toMeasurements().single().metric).isEqualTo(MetricId.RESTING_HEART_RATE)
        val bp =
            BloodPressureRecord(t0, offset, watch, Pressure.millimetersOfMercury(118.0), Pressure.millimetersOfMercury(76.0))
                .toMeasurements()
        assertThat(bp.associate { it.metric to it.value })
            .containsExactly(MetricId.BLOOD_PRESSURE_SYSTOLIC, 118.0, MetricId.BLOOD_PRESSURE_DIASTOLIC, 76.0)
    }

    @Test
    fun sleepStagesAreSortedAndMapped() {
        val start = Instant.parse("2030-01-10T04:00:00Z")
        val mid = Instant.parse("2030-01-10T08:00:00Z")
        val end = Instant.parse("2030-01-10T12:00:00Z")
        val session =
            SleepSessionRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                metadata = watch,
                stages =
                    listOf(
                        SleepSessionRecord.Stage(mid, end, SleepSessionRecord.STAGE_TYPE_REM),
                        SleepSessionRecord.Stage(start, mid, SleepSessionRecord.STAGE_TYPE_DEEP)
                    )
            ).toSleepSession()
        assertThat(session.stages.map { it.type }).containsExactly(SleepStageType.DEEP, SleepStageType.REM).inOrder()
        assertThat(session.end.localDate).isEqualTo(LocalDate.of(2030, 1, 10))
    }

    @Test
    fun exerciseTypeMapsToCategoryAndKeepsRawType() {
        val run =
            ExerciseSessionRecord(
                startTime = t0,
                startZoneOffset = offset,
                endTime = t1,
                endZoneOffset = offset,
                metadata = watch,
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
            ).toWorkout()
        assertThat(run.category).isEqualTo(WorkoutCategory.RUNNING)
        assertThat(run.sourceExerciseType).isEqualTo(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL)
        assertThat(run.distanceMeters).isNull()

        val other = run.copy(category = WorkoutCategory.OTHER)
        assertThat(other.category).isEqualTo(WorkoutCategory.OTHER)
    }

    @Test
    fun missingOffsetFallsBackToUtc() {
        assertThat(recordTime(t0, null).zoneOffset).isEqualTo(ZoneOffset.UTC)
    }
}
