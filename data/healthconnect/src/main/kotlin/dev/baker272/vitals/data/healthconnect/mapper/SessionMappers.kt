package dev.baker272.vitals.data.healthconnect.mapper

import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.RecordingMethod
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutSession

/** Writer details of a record. */
fun Metadata.toOrigin(): DataOrigin = DataOrigin(
    packageName = dataOrigin.packageName,
    recordingMethod =
        when (recordingMethod) {
            Metadata.RECORDING_METHOD_ACTIVELY_RECORDED -> RecordingMethod.ACTIVELY_RECORDED
            Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED -> RecordingMethod.AUTOMATICALLY_RECORDED
            Metadata.RECORDING_METHOD_MANUAL_ENTRY -> RecordingMethod.MANUAL_ENTRY
            else -> RecordingMethod.UNKNOWN
        },
    deviceKind =
        when (device?.type) {
            Device.TYPE_WATCH -> DeviceKind.WATCH
            Device.TYPE_PHONE -> DeviceKind.PHONE
            Device.TYPE_SCALE -> DeviceKind.SCALE
            Device.TYPE_RING -> DeviceKind.RING
            Device.TYPE_FITNESS_BAND -> DeviceKind.FITNESS_BAND
            Device.TYPE_CHEST_STRAP -> DeviceKind.CHEST_STRAP
            Device.TYPE_HEAD_MOUNTED -> DeviceKind.HEAD_MOUNTED
            Device.TYPE_SMART_DISPLAY -> DeviceKind.SMART_DISPLAY
            else -> DeviceKind.UNKNOWN
        }
)

/** Maps a sleep session with its stages, ordered by start. Stages take the session's start offset. */
fun SleepSessionRecord.toSleepSession(): SleepSession = SleepSession(
    sourceId = metadata.id,
    start = recordTime(startTime, startZoneOffset),
    end = recordTime(endTime, endZoneOffset),
    stages =
        stages.sortedBy { it.startTime }.map {
            SleepStage(sleepStageType(it.stage), recordTime(it.startTime, startZoneOffset), recordTime(it.endTime, startZoneOffset))
        },
    origin = metadata.toOrigin(),
    title = title
)

private fun sleepStageType(stage: Int): SleepStageType = when (stage) {
    SleepSessionRecord.STAGE_TYPE_AWAKE -> SleepStageType.AWAKE
    SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> SleepStageType.AWAKE_IN_BED
    SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageType.OUT_OF_BED
    SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStageType.SLEEPING
    SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStageType.LIGHT
    SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
    SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
    else -> SleepStageType.UNKNOWN
}

/**
 * Maps an exercise session. Totals and heart rate are not part of the session record; the repository fills them from the
 * aggregate API over the session window.
 */
fun ExerciseSessionRecord.toWorkout(): WorkoutSession = WorkoutSession(
    sourceId = metadata.id,
    category = workoutCategory(exerciseType),
    sourceExerciseType = exerciseType,
    start = recordTime(startTime, startZoneOffset),
    end = recordTime(endTime, endZoneOffset),
    origin = metadata.toOrigin(),
    title = title
)

private val CATEGORIES: Map<Int, WorkoutCategory> =
    buildMap {
        put(ExerciseSessionRecord.EXERCISE_TYPE_WALKING, WorkoutCategory.WALKING)
        listOf(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL)
            .forEach { put(it, WorkoutCategory.RUNNING) }
        listOf(ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY)
            .forEach { put(it, WorkoutCategory.CYCLING) }
        listOf(ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER)
            .forEach { put(it, WorkoutCategory.SWIMMING) }
        put(ExerciseSessionRecord.EXERCISE_TYPE_HIKING, WorkoutCategory.HIKING)
        listOf(
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS,
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING
        ).forEach { put(it, WorkoutCategory.STRENGTH) }
        listOf(
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
            ExerciseSessionRecord.EXERCISE_TYPE_PILATES,
            ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING
        ).forEach { put(it, WorkoutCategory.YOGA_AND_STRETCHING) }
        listOf(
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL,
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE,
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE
        ).forEach { put(it, WorkoutCategory.ELLIPTICAL_AND_ROWING) }
        listOf(
            ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON,
            ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL,
            ExerciseSessionRecord.EXERCISE_TYPE_SOCCER,
            ExerciseSessionRecord.EXERCISE_TYPE_TENNIS,
            ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS,
            ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL,
            ExerciseSessionRecord.EXERCISE_TYPE_GOLF,
            ExerciseSessionRecord.EXERCISE_TYPE_SQUASH
        ).forEach { put(it, WorkoutCategory.SPORTS) }
    }

private fun workoutCategory(type: Int): WorkoutCategory = CATEGORIES[type] ?: WorkoutCategory.OTHER
