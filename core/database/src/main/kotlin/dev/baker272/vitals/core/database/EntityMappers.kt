package dev.baker272.vitals.core.database

import dev.baker272.vitals.core.database.dao.SleepSessionWithStages
import dev.baker272.vitals.core.database.entity.MeasurementEntity
import dev.baker272.vitals.core.database.entity.SleepSessionEntity
import dev.baker272.vitals.core.database.entity.SleepStageEntity
import dev.baker272.vitals.core.database.entity.WorkoutEntity
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutSession

/** Row id for a record from [source]. */
fun rowId(source: String, sourceId: String): String = "$source:$sourceId"

/** Maps a reading from [source] to its row. */
fun Measurement.toEntity(source: String) = MeasurementEntity(
    id = rowId(source, sourceId),
    source = source,
    sourceId = sourceId,
    metric = metric.key,
    localEpochDay = start.localDate.toEpochDay(),
    time = timeColumns(start, end),
    value = value,
    origin = origin.toColumns()
)

/** Maps a row back to a reading, or null if the metric key is unknown to this app version. */
fun MeasurementEntity.toModel(): Measurement? =
    MetricId.fromKey(metric)?.let { id -> Measurement(sourceId, id, time.start, time.end, value, origin.toModel()) }

/** Maps a sleep session from [source] to its session row and stage rows. */
fun SleepSession.toEntities(source: String): Pair<SleepSessionEntity, List<SleepStageEntity>> {
    val id = rowId(source, sourceId)
    val session =
        SleepSessionEntity(
            id = id,
            source = source,
            sourceId = sourceId,
            endLocalEpochDay = end.localDate.toEpochDay(),
            time = timeColumns(start, end),
            title = title,
            origin = origin.toColumns()
        )
    val rows = stages.mapIndexed { index, stage -> SleepStageEntity(id, index, stage.type.name, timeColumns(stage.start, stage.end)) }
    return session to rows
}

/** Maps a session row and its stages back to the model. */
fun SleepSessionWithStages.toModel() = SleepSession(
    sourceId = session.sourceId,
    start = session.time.start,
    end = session.time.end,
    stages =
        stages
            .sortedBy { it.stageIndex }
            .map { SleepStage(enumOrDefault(it.type, SleepStageType.UNKNOWN), it.time.start, it.time.end) },
    origin = session.origin.toModel(),
    title = session.title
)

/** Maps a workout from [source] to its row. */
fun WorkoutSession.toEntity(source: String) = WorkoutEntity(
    id = rowId(source, sourceId),
    source = source,
    sourceId = sourceId,
    category = category.name,
    sourceExerciseType = sourceExerciseType,
    startLocalEpochDay = start.localDate.toEpochDay(),
    time = timeColumns(start, end),
    title = title,
    distanceMeters = distanceMeters,
    activeKilocalories = activeKilocalories,
    averageHeartRate = averageHeartRate,
    maxHeartRate = maxHeartRate,
    origin = origin.toColumns()
)

/** Maps a workout row back to the model. */
fun WorkoutEntity.toModel() = WorkoutSession(
    sourceId = sourceId,
    category = enumOrDefault(category, WorkoutCategory.OTHER),
    sourceExerciseType = sourceExerciseType,
    start = time.start,
    end = time.end,
    origin = origin.toModel(),
    title = title,
    distanceMeters = distanceMeters,
    activeKilocalories = activeKilocalories,
    averageHeartRate = averageHeartRate,
    maxHeartRate = maxHeartRate
)
