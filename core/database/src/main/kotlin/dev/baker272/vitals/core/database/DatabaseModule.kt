package dev.baker272.vitals.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Provides the database and its DAOs. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    /** The single database instance. */
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): VitalsDatabase =
        Room.databaseBuilder(context, VitalsDatabase::class.java, VitalsDatabase.NAME).build()

    /** Raw readings DAO. */
    @Provides
    fun measurementDao(db: VitalsDatabase) = db.measurementDao()

    /** Daily totals DAO. */
    @Provides
    fun dailyTotalDao(db: VitalsDatabase) = db.dailyTotalDao()

    /** Daily ranges DAO. */
    @Provides
    fun dailyRangeDao(db: VitalsDatabase) = db.dailyRangeDao()

    /** Sleep DAO. */
    @Provides
    fun sleepDao(db: VitalsDatabase) = db.sleepDao()

    /** Workout DAO. */
    @Provides
    fun workoutDao(db: VitalsDatabase) = db.workoutDao()

    /** Workout heart rate DAO. */
    @Provides
    fun workoutHeartRateDao(db: VitalsDatabase) = db.workoutHeartRateDao()

    /** Daily heart rate histogram DAO. */
    @Provides
    fun heartRateHistogramDao(db: VitalsDatabase) = db.heartRateHistogramDao()

    /** Sync state DAO. */
    @Provides
    fun syncStateDao(db: VitalsDatabase) = db.syncStateDao()
}
