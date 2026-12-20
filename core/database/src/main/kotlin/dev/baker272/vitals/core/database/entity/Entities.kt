package dev.baker272.vitals.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Columns shared by every cached row: when it happened and where it came from.
 *
 * Instants are epoch milliseconds in UTC with the offset the record was created in. `local_epoch_day` is the owner's local day
 * at that offset, precomputed so day-range queries never depend on the phone's current time zone.
 */
data class TimeColumns(
    @ColumnInfo(name = "start_epoch_ms") val startEpochMs: Long,
    @ColumnInfo(name = "start_offset_s") val startOffsetSeconds: Int,
    @ColumnInfo(name = "end_epoch_ms") val endEpochMs: Long,
    @ColumnInfo(name = "end_offset_s") val endOffsetSeconds: Int
)

/** Writer of a cached row, as reported by the source. Enum columns hold the model enum name. */
data class OriginColumns(
    @ColumnInfo(name = "origin_package") val packageName: String,
    @ColumnInfo(name = "recording_method") val recordingMethod: String,
    @ColumnInfo(name = "device_kind") val deviceKind: String
)

/** One raw reading. [id] is `<source>:<sourceId>` so rows from different sources never collide. */
@Entity(
    tableName = "measurement",
    indices = [Index("metric", "local_epoch_day"), Index("source", "source_id", unique = true)]
)
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val source: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    val metric: String,
    @ColumnInfo(name = "local_epoch_day") val localEpochDay: Long,
    @Embedded val time: TimeColumns,
    val value: Double,
    @Embedded val origin: OriginColumns
)

/**
 * One source's deduplicated daily total for a SUM metric, keyed by the owner's local day. Several sources may hold a total for
 * the same day; the repository chooses which one to show.
 */
@Entity(tableName = "daily_total", primaryKeys = ["source", "metric", "local_epoch_day"])
data class DailyTotalEntity(
    val source: String,
    val metric: String,
    @ColumnInfo(name = "local_epoch_day") val localEpochDay: Long,
    val value: Double,
    @ColumnInfo(name = "updated_epoch_ms") val updatedEpochMs: Long
)

/**
 * One source's daily range for a RANGE metric such as heart rate, computed by the source so raw samples are not cached.
 * Keyed like [DailyTotalEntity].
 */
@Entity(tableName = "daily_range", primaryKeys = ["source", "metric", "local_epoch_day"])
data class DailyRangeEntity(
    val source: String,
    val metric: String,
    @ColumnInfo(name = "local_epoch_day") val localEpochDay: Long,
    val min: Double,
    val max: Double,
    val average: Double,
    @ColumnInfo(name = "sample_count") val sampleCount: Long,
    @ColumnInfo(name = "updated_epoch_ms") val updatedEpochMs: Long
)

/** One sleep session. Stages live in [SleepStageEntity]. `end_local_epoch_day` is the day the owner woke up. */
@Entity(
    tableName = "sleep_session",
    indices = [Index("end_local_epoch_day"), Index("source", "source_id", unique = true)]
)
data class SleepSessionEntity(
    @PrimaryKey val id: String,
    val source: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    @ColumnInfo(name = "end_local_epoch_day") val endLocalEpochDay: Long,
    @Embedded val time: TimeColumns,
    val title: String?,
    @Embedded val origin: OriginColumns
)

/** One stage of a sleep session, deleted with its session. */
@Entity(
    tableName = "sleep_stage",
    primaryKeys = ["session_id", "stage_index"],
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class SleepStageEntity(
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "stage_index") val stageIndex: Int,
    val type: String,
    @Embedded val time: TimeColumns
)

/** One workout. Totals are nullable because many sources do not write them. Routes are not cached in schema 1. */
@Entity(
    tableName = "workout",
    indices = [Index("start_local_epoch_day"), Index("source", "source_id", unique = true)]
)
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val source: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    val category: String,
    @ColumnInfo(name = "source_exercise_type") val sourceExerciseType: Int,
    @ColumnInfo(name = "start_local_epoch_day") val startLocalEpochDay: Long,
    @Embedded val time: TimeColumns,
    val title: String?,
    @ColumnInfo(name = "distance_m") val distanceMeters: Double?,
    @ColumnInfo(name = "active_kcal") val activeKilocalories: Double?,
    @ColumnInfo(name = "avg_heart_rate") val averageHeartRate: Double?,
    @ColumnInfo(name = "max_heart_rate") val maxHeartRate: Double?,
    @Embedded val origin: OriginColumns
)

/**
 * Per-source sync bookkeeping.
 *
 * @property tokenScope sorted, comma-separated metric keys that [changesToken] follows. When the granted metrics differ, the
 *   token no longer covers them and the next sync is a full resync.
 * @property lastFullSyncEpochMs time of the last bounded time-range resync, used to schedule the periodic one.
 */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val source: String,
    @ColumnInfo(name = "changes_token") val changesToken: String?,
    @ColumnInfo(name = "last_success_epoch_ms") val lastSuccessEpochMs: Long?,
    @ColumnInfo(name = "token_scope") val tokenScope: String? = null,
    @ColumnInfo(name = "last_full_sync_epoch_ms") val lastFullSyncEpochMs: Long? = null
)

/**
 * Heart rate during one workout, downsampled to one row per 10 second bin. [offsetSeconds] is the bin start in seconds from the
 * workout start and [bpm] the mean of the raw samples in that bin. Empty bins are not stored, so gaps stay gaps. Rows are
 * deleted with their workout.
 */
@Entity(
    tableName = "workout_hr_sample",
    primaryKeys = ["workout_id", "offset_s"],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workout_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WorkoutHeartRateSampleEntity(
    @ColumnInfo(name = "workout_id") val workoutId: String,
    @ColumnInfo(name = "offset_s") val offsetSeconds: Int,
    val bpm: Double
)

/**
 * Time one source's heart rate spent in one 5 bpm bucket on one local day. [bucketBpm] is the bucket's lower bound, from 30 to
 * 225; readings outside that span are counted in the edge buckets. There is no time of day below a day, so the raw series is
 * not kept. Zones are computed from these rows at read time.
 */
@Entity(tableName = "daily_hr_histogram", primaryKeys = ["source", "local_epoch_day", "bucket_bpm"])
data class DailyHeartRateHistogramEntity(
    val source: String,
    @ColumnInfo(name = "local_epoch_day") val localEpochDay: Long,
    @ColumnInfo(name = "bucket_bpm") val bucketBpm: Int,
    val seconds: Long
)
