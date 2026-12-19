package dev.baker272.vitals.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import dev.baker272.vitals.core.database.dao.DailyRangeDao
import dev.baker272.vitals.core.database.dao.DailyTotalDao
import dev.baker272.vitals.core.database.dao.DiagnosticsDao
import dev.baker272.vitals.core.database.dao.MeasurementDao
import dev.baker272.vitals.core.database.dao.SleepDao
import dev.baker272.vitals.core.database.dao.SyncStateDao
import dev.baker272.vitals.core.database.dao.WorkoutDao
import dev.baker272.vitals.core.database.entity.DailyRangeEntity
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.database.entity.MeasurementEntity
import dev.baker272.vitals.core.database.entity.SleepSessionEntity
import dev.baker272.vitals.core.database.entity.SleepStageEntity
import dev.baker272.vitals.core.database.entity.SyncStateEntity
import dev.baker272.vitals.core.database.entity.WorkoutEntity

/**
 * The on-device cache of health records. It is a cache: Health Connect stays the source of truth, so "delete all app data"
 * can drop it safely. Every schema change needs a reviewed migration and an exported schema under `schemas/`.
 */
@Database(
    entities = [
        MeasurementEntity::class,
        DailyTotalEntity::class,
        DailyRangeEntity::class,
        SleepSessionEntity::class,
        SleepStageEntity::class,
        WorkoutEntity::class,
        SyncStateEntity::class
    ],
    version = VitalsDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [
        // 2: adds daily_range; sync_state gains token_scope and last_full_sync_epoch_ms (nullable, no data change).
        AutoMigration(from = 1, to = 2)
    ]
)
abstract class VitalsDatabase : RoomDatabase() {
    /** Raw readings. */
    abstract fun measurementDao(): MeasurementDao

    /** Daily totals for SUM metrics. */
    abstract fun dailyTotalDao(): DailyTotalDao

    /** Daily ranges for RANGE metrics. */
    abstract fun dailyRangeDao(): DailyRangeDao

    /** Sleep sessions and stages. */
    abstract fun sleepDao(): SleepDao

    /** Workouts. */
    abstract fun workoutDao(): WorkoutDao

    /** Sync bookkeeping. */
    abstract fun syncStateDao(): SyncStateDao

    /** Read-only counts and times for diagnostics. */
    abstract fun diagnosticsDao(): DiagnosticsDao

    /** Schema constants. */
    companion object {
        /** Current schema version. */
        const val VERSION = 2

        /** File name of the on-device database. */
        const val NAME = "vitals.db"
    }
}
