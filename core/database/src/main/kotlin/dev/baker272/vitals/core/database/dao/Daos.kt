package dev.baker272.vitals.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import dev.baker272.vitals.core.database.entity.DailyRangeEntity
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.database.entity.MeasurementEntity
import dev.baker272.vitals.core.database.entity.OriginColumns
import dev.baker272.vitals.core.database.entity.SleepSessionEntity
import dev.baker272.vitals.core.database.entity.SleepStageEntity
import dev.baker272.vitals.core.database.entity.SyncStateEntity
import dev.baker272.vitals.core.database.entity.WorkoutEntity
import kotlinx.coroutines.flow.Flow

/** Raw readings. Day arguments are local epoch days, inclusive. */
@Dao
interface MeasurementDao {
    /** Inserts or replaces readings by id. */
    @Upsert
    suspend fun upsert(rows: List<MeasurementEntity>)

    /** Readings of [metric] on local days `[fromDay, toDay]`, oldest first. */
    @Query(
        "SELECT * FROM measurement WHERE metric = :metric AND local_epoch_day BETWEEN :fromDay AND :toDay ORDER BY start_epoch_ms"
    )
    fun observe(metric: String, fromDay: Long, toDay: Long): Flow<List<MeasurementEntity>>

    /** Distinct metric keys that have at least one cached reading. */
    @Query("SELECT DISTINCT metric FROM measurement")
    fun observeMetricsWithData(): Flow<List<String>>

    /** Removes readings deleted at the source. */
    @Query("DELETE FROM measurement WHERE source = :source AND source_id IN (:sourceIds)")
    suspend fun deleteBySourceIds(source: String, sourceIds: List<String>)

    /**
     * Removes the readings of one source record. Series records are stored as `<sourceId>#<suffix>`, one row per sample, so
     * every row of the series goes with it.
     */
    @Query(
        "DELETE FROM measurement WHERE source = :source AND " +
            "(source_id = :sourceId OR substr(source_id, 1, length(:sourceId) + 1) = :sourceId || '#')"
    )
    suspend fun deleteRecord(source: String, sourceId: String)

    /** Metric and local day of every row of one source record, matched as in [deleteRecord]. */
    @Query(
        "SELECT DISTINCT metric, local_epoch_day FROM measurement WHERE source = :source AND " +
            "(source_id = :sourceId OR substr(source_id, 1, length(:sourceId) + 1) = :sourceId || '#')"
    )
    suspend fun daysOfRecord(source: String, sourceId: String): List<MetricDay>

    /** Removes every reading of [metric] from [source]. */
    @Query("DELETE FROM measurement WHERE source = :source AND metric = :metric")
    suspend fun deleteMetric(source: String, metric: String)

    /** The most recent reading of [metric] from [source], or null if none is cached. */
    @Query("SELECT * FROM measurement WHERE source = :source AND metric = :metric ORDER BY start_epoch_ms DESC LIMIT 1")
    suspend fun latest(source: String, metric: String): MeasurementEntity?

    /** Removes [metric] readings in a time window before a time-range resync replaces them. */
    @Query("DELETE FROM measurement WHERE source = :source AND metric = :metric AND start_epoch_ms >= :fromMs AND start_epoch_ms < :toMs")
    suspend fun deleteRange(source: String, metric: String, fromMs: Long, toMs: Long)
}

/** A metric key and local epoch day, as stored on a measurement row. */
data class MetricDay(val metric: String, @ColumnInfo(name = "local_epoch_day") val localEpochDay: Long)

/** Deduplicated daily totals for SUM metrics, per source. */
@Dao
interface DailyTotalDao {
    /** Inserts or replaces totals by metric and day. */
    @Upsert
    suspend fun upsert(rows: List<DailyTotalEntity>)

    /** Removes [source]'s totals of [metric] on local days `[fromDay, toDay]` before fresh totals replace them. */
    @Query("DELETE FROM daily_total WHERE source = :source AND metric = :metric AND local_epoch_day BETWEEN :fromDay AND :toDay")
    suspend fun deleteRange(source: String, metric: String, fromDay: Long, toDay: Long)

    /** Removes every total of [metric] from [source], when its read access is revoked. */
    @Query("DELETE FROM daily_total WHERE source = :source AND metric = :metric")
    suspend fun deleteMetric(source: String, metric: String)

    /** Distinct metric keys that have at least one cached total. */
    @Query("SELECT DISTINCT metric FROM daily_total")
    fun observeMetricsWithData(): Flow<List<String>>

    /** Totals of [metric] on local days `[fromDay, toDay]`, oldest first. */
    @Query("SELECT * FROM daily_total WHERE metric = :metric AND local_epoch_day BETWEEN :fromDay AND :toDay ORDER BY local_epoch_day")
    fun observe(metric: String, fromDay: Long, toDay: Long): Flow<List<DailyTotalEntity>>
}

/** Daily ranges for RANGE metrics, per source. */
@Dao
interface DailyRangeDao {
    /** Inserts or replaces ranges by source, metric and day. */
    @Upsert
    suspend fun upsert(rows: List<DailyRangeEntity>)

    /** Removes [source]'s ranges of [metric] on local days `[fromDay, toDay]` before fresh ranges replace them. */
    @Query("DELETE FROM daily_range WHERE source = :source AND metric = :metric AND local_epoch_day BETWEEN :fromDay AND :toDay")
    suspend fun deleteRange(source: String, metric: String, fromDay: Long, toDay: Long)

    /** Removes every range of [metric] from [source], when its read access is revoked. */
    @Query("DELETE FROM daily_range WHERE source = :source AND metric = :metric")
    suspend fun deleteMetric(source: String, metric: String)

    /** Distinct metric keys that have at least one cached range. */
    @Query("SELECT DISTINCT metric FROM daily_range")
    fun observeMetricsWithData(): Flow<List<String>>

    /** Ranges of [metric] on local days `[fromDay, toDay]`, oldest first. */
    @Query("SELECT * FROM daily_range WHERE metric = :metric AND local_epoch_day BETWEEN :fromDay AND :toDay ORDER BY local_epoch_day")
    fun observe(metric: String, fromDay: Long, toDay: Long): Flow<List<DailyRangeEntity>>
}

/** A sleep session with its stages, in stage order. */
data class SleepSessionWithStages(
    @Embedded val session: SleepSessionEntity,
    @Relation(parentColumn = "id", entityColumn = "session_id") val stages: List<SleepStageEntity>
)

/** Sleep sessions and stages. */
@Dao
interface SleepDao {
    /** Inserts or replaces a session row. */
    @Upsert
    suspend fun upsertSessions(rows: List<SleepSessionEntity>)

    /** Inserts or replaces stage rows. */
    @Upsert
    suspend fun upsertStages(rows: List<SleepStageEntity>)

    /** Removes the stages of [sessionIds], before their replacement stages are written. */
    @Query("DELETE FROM sleep_stage WHERE session_id IN (:sessionIds)")
    suspend fun deleteStages(sessionIds: List<String>)

    /** Writes sessions and replaces their stages in one transaction. */
    @Transaction
    suspend fun replace(sessions: List<SleepSessionEntity>, stages: List<SleepStageEntity>) {
        upsertSessions(sessions)
        deleteStages(sessions.map { it.id })
        upsertStages(stages)
    }

    /** Sessions that end on local days `[fromDay, toDay]`, oldest first. */
    @Transaction
    @Query("SELECT * FROM sleep_session WHERE end_local_epoch_day BETWEEN :fromDay AND :toDay ORDER BY start_epoch_ms")
    fun observe(fromDay: Long, toDay: Long): Flow<List<SleepSessionWithStages>>

    /** Removes [source]'s sessions that end in `[fromMs, toMs)` before a time-range resync replaces them. */
    @Query("DELETE FROM sleep_session WHERE source = :source AND end_epoch_ms >= :fromMs AND end_epoch_ms < :toMs")
    suspend fun deleteRange(source: String, fromMs: Long, toMs: Long)

    /** Removes every session from [source], when sleep read access is revoked; stages cascade. */
    @Query("DELETE FROM sleep_session WHERE source = :source")
    suspend fun deleteAll(source: String)

    /** Whether any sleep session is cached. */
    @Query("SELECT EXISTS(SELECT 1 FROM sleep_session)")
    fun observeHasData(): Flow<Boolean>

    /** Removes sessions deleted at the source; their stages cascade. */
    @Query("DELETE FROM sleep_session WHERE source = :source AND source_id IN (:sourceIds)")
    suspend fun deleteBySourceIds(source: String, sourceIds: List<String>)
}

/** Workouts. */
@Dao
interface WorkoutDao {
    /** Inserts or replaces workouts by id. */
    @Upsert
    suspend fun upsert(rows: List<WorkoutEntity>)

    /** Workouts that start on local days `[fromDay, toDay]`, newest first. */
    @Query("SELECT * FROM workout WHERE start_local_epoch_day BETWEEN :fromDay AND :toDay ORDER BY start_epoch_ms DESC")
    fun observe(fromDay: Long, toDay: Long): Flow<List<WorkoutEntity>>

    /** Removes [source]'s workouts that start in `[fromMs, toMs)` before a time-range resync replaces them. */
    @Query("DELETE FROM workout WHERE source = :source AND start_epoch_ms >= :fromMs AND start_epoch_ms < :toMs")
    suspend fun deleteRange(source: String, fromMs: Long, toMs: Long)

    /** Removes every workout from [source], when workout read access is revoked. */
    @Query("DELETE FROM workout WHERE source = :source")
    suspend fun deleteAll(source: String)

    /** Removes workouts deleted at the source. */
    @Query("DELETE FROM workout WHERE source = :source AND source_id IN (:sourceIds)")
    suspend fun deleteBySourceIds(source: String, sourceIds: List<String>)
}

/** Sync bookkeeping. */
@Dao
interface SyncStateDao {
    /** Inserts or replaces the state of one source. */
    @Upsert
    suspend fun upsert(row: SyncStateEntity)

    /** State of [source], or null before its first sync. */
    @Query("SELECT * FROM sync_state WHERE source = :source")
    suspend fun get(source: String): SyncStateEntity?

    /** Observes the state of [source]. */
    @Query("SELECT * FROM sync_state WHERE source = :source")
    fun observe(source: String): Flow<SyncStateEntity?>
}

/** Days with cached values for one metric. */
data class MetricDays(val metric: String, val days: Int)

/** End of the newest cached reading of one metric. */
data class MetricNewest(val metric: String, @ColumnInfo(name = "newest_epoch_ms") val newestEpochMs: Long)

/** One writer of cached readings of a metric. */
data class MetricOrigin(val metric: String, @Embedded val origin: OriginColumns)

/** Read-only counts and times for the diagnostics screen. Never returns values. Day arguments are local epoch days. */
@Dao
interface DiagnosticsDao {
    /** Distinct local days from [fromDay] on with a reading, total or range, per metric. */
    @Query(
        "SELECT metric, COUNT(DISTINCT local_epoch_day) AS days FROM (" +
            "SELECT metric, local_epoch_day FROM measurement WHERE local_epoch_day >= :fromDay " +
            "UNION SELECT metric, local_epoch_day FROM daily_total WHERE local_epoch_day >= :fromDay " +
            "UNION SELECT metric, local_epoch_day FROM daily_range WHERE local_epoch_day >= :fromDay) GROUP BY metric"
    )
    fun observeDaysWithData(fromDay: Long): Flow<List<MetricDays>>

    /** End time of the newest cached reading per metric. */
    @Query("SELECT metric, MAX(end_epoch_ms) AS newest_epoch_ms FROM measurement GROUP BY metric")
    fun observeNewest(): Flow<List<MetricNewest>>

    /** Distinct writers of cached readings per metric. */
    @Query("SELECT DISTINCT metric, origin_package, recording_method, device_kind FROM measurement")
    fun observeOrigins(): Flow<List<MetricOrigin>>

    /** Distinct local wake-up days from [fromDay] on with a sleep session. */
    @Query("SELECT COUNT(DISTINCT end_local_epoch_day) FROM sleep_session WHERE end_local_epoch_day >= :fromDay")
    fun observeSleepDays(fromDay: Long): Flow<Int>

    /** End time of the newest sleep session, or null if none. */
    @Query("SELECT MAX(end_epoch_ms) FROM sleep_session")
    fun observeSleepNewest(): Flow<Long?>

    /** Distinct writers of cached sleep sessions. */
    @Query("SELECT DISTINCT origin_package, recording_method, device_kind FROM sleep_session")
    fun observeSleepOrigins(): Flow<List<OriginColumns>>

    /** Distinct local start days from [fromDay] on with a workout. */
    @Query("SELECT COUNT(DISTINCT start_local_epoch_day) FROM workout WHERE start_local_epoch_day >= :fromDay")
    fun observeWorkoutDays(fromDay: Long): Flow<Int>

    /** End time of the newest workout, or null if none. */
    @Query("SELECT MAX(end_epoch_ms) FROM workout")
    fun observeWorkoutNewest(): Flow<Long?>

    /** Distinct writers of cached workouts. */
    @Query("SELECT DISTINCT origin_package, recording_method, device_kind FROM workout")
    fun observeWorkoutOrigins(): Flow<List<OriginColumns>>

    /** How many cached workouts each raw exercise type code has, most common first. Codes only, never a reading. */
    @Query("SELECT source_exercise_type AS code, COUNT(*) AS count FROM workout GROUP BY source_exercise_type ORDER BY count DESC, code")
    fun observeWorkoutTypes(): Flow<List<ExerciseTypeRow>>
}

/** One raw exercise type code and how many cached workouts carry it. */
data class ExerciseTypeRow(val code: Int, val count: Int)
