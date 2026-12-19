package dev.baker272.vitals.data.repository.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.data.repository.DataEraser
import dev.baker272.vitals.data.repository.HealthRepository
import dev.baker272.vitals.data.repository.RoomDataEraser
import dev.baker272.vitals.data.repository.RoomHealthRepository
import dev.baker272.vitals.data.repository.SyncScheduler
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.SyncRunner
import dev.baker272.vitals.data.repository.sync.WorkManagerSyncScheduler
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Singleton

/** Wires the cache-backed repository and its sync. */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    /** System time in the phone's current zone, looked up on every call so travel is picked up without a restart. */
    @Provides
    @Singleton
    fun clock(): Clock = CurrentZoneClock

    /** The one sync runner of the process. */
    @Provides
    @Singleton
    fun syncRunner(source: HealthSource, database: VitalsDatabase, clock: Clock): SyncRunner =
        SyncRunner(source, HealthSyncer(source, database, clock))

    /** WorkManager-backed scheduler. */
    @Provides
    @Singleton
    fun syncScheduler(@ApplicationContext context: Context): SyncScheduler = WorkManagerSyncScheduler(context)

    /** The repository every feature reads from. */
    @Provides
    @Singleton
    fun healthRepository(database: VitalsDatabase, runner: SyncRunner, scheduler: SyncScheduler, clock: Clock): HealthRepository =
        RoomHealthRepository(database, runner, scheduler, clock = clock)

    /** Erases the cache and settings for "Delete all app data". */
    @Provides
    @Singleton
    fun dataEraser(database: VitalsDatabase, settings: SettingsStore, scheduler: SyncScheduler, runner: SyncRunner): DataEraser =
        RoomDataEraser(database, settings, scheduler, runner)

    private object CurrentZoneClock : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()

        override fun withZone(zone: ZoneId): Clock = Clock.system(zone)

        override fun instant(): Instant = Instant.now()
    }
}
