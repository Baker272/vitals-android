package dev.baker272.vitals.core.model

import java.time.Duration

/** Sleep stage labels, matching the stages Health Connect can report. */
enum class SleepStageType {
    UNKNOWN,
    AWAKE,
    AWAKE_IN_BED,
    OUT_OF_BED,
    SLEEPING,
    LIGHT,
    DEEP,
    REM
}

/** One continuous stretch of a single sleep stage. */
data class SleepStage(val type: SleepStageType, val start: RecordTime, val end: RecordTime) {
    init {
        require(!end.instant.isBefore(start.instant)) { "end must not be before start" }
    }
}

/**
 * One sleep session with optional stages.
 *
 * The session belongs to the local day it ends on, which is when the owner wakes up.
 */
data class SleepSession(
    val sourceId: String,
    val start: RecordTime,
    val end: RecordTime,
    val stages: List<SleepStage>,
    val origin: DataOrigin,
    val title: String? = null
) {
    init {
        require(end.instant.isAfter(start.instant)) { "end must be after start" }
    }

    /** Time in bed, from start to end. */
    val duration: Duration get() = Duration.between(start.instant, end.instant)

    /**
     * Time asleep: the sum of sleeping stages when stages exist, otherwise the whole session.
     */
    val asleepDuration: Duration
        get() =
            if (stages.isEmpty()) {
                duration
            } else {
                stages
                    .filter { it.type in ASLEEP_STAGES }
                    .fold(Duration.ZERO) { acc, stage -> acc + Duration.between(stage.start.instant, stage.end.instant) }
            }

    private companion object {
        val ASLEEP_STAGES = setOf(SleepStageType.SLEEPING, SleepStageType.LIGHT, SleepStageType.DEEP, SleepStageType.REM)
    }
}

/**
 * Coarse workout categories for icons and filters. The source's exact exercise type is kept in [WorkoutSession.sourceExerciseType].
 */
enum class WorkoutCategory {
    WALKING,
    RUNNING,
    CYCLING,
    SWIMMING,
    HIKING,
    STRENGTH,
    YOGA_AND_STRETCHING,
    ELLIPTICAL_AND_ROWING,
    SPORTS,
    OTHER
}

/** One location fix on a workout route. */
data class RoutePoint(val time: RecordTime, val latitude: Double, val longitude: Double, val altitudeMeters: Double? = null)

/**
 * One workout. Totals are optional because many sources do not write them; missing totals are shown as missing, not zero.
 *
 * @property sourceExerciseType the source's raw exercise type code, kept so no detail is lost in [category].
 * @property route null when the source wrote no route or the route permission is not granted.
 */
data class WorkoutSession(
    val sourceId: String,
    val category: WorkoutCategory,
    val sourceExerciseType: Int,
    val start: RecordTime,
    val end: RecordTime,
    val origin: DataOrigin,
    val title: String? = null,
    val distanceMeters: Double? = null,
    val activeKilocalories: Double? = null,
    val averageHeartRate: Double? = null,
    val maxHeartRate: Double? = null,
    val route: List<RoutePoint>? = null
) {
    init {
        require(end.instant.isAfter(start.instant)) { "end must be after start" }
    }

    /** Elapsed time from start to end. */
    val duration: Duration get() = Duration.between(start.instant, end.instant)
}
