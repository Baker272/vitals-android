package dev.baker272.vitals.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.baker272.vitals.core.database.dao.DailyTotalDao
import dev.baker272.vitals.core.database.dao.MeasurementDao
import dev.baker272.vitals.core.database.dao.SleepDao
import dev.baker272.vitals.core.database.dao.SyncStateDao
import dev.baker272.vitals.core.database.dao.WorkoutDao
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
        SleepSessionEntity::class,
        SleepStageEntity::class,
        WorkoutEntity::class,
        SyncStateEntity::class
    ],
    version = VitalsDatabase.VERSION,
    exportSchema = true
)
abstract class VitalsDatabase : RoomDatabase() {
    /** Raw readings. */
    abstract fun measurementDao(): MeasurementDao

    /** Daily totals for SUM metrics. */
    abstract fun dailyTotalDao(): DailyTotalDao

    /** Sleep sessions and stages. */
    abstract fun sleepDao(): SleepDao

    /** Workouts. */
    abstract fun workoutDao(): WorkoutDao

    /** Sync bookkeeping. */
    abstract fun syncStateDao(): SyncStateDao

    /** Schema constants. */
    companion object {
        /** Current schema version. */
        const val VERSION = 1

        /** File name of the on-device database. */
        const val NAME = "vitals.db"
    }
}
