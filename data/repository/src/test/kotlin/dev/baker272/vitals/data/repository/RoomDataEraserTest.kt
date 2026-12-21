package dev.baker272.vitals.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.testing.FakeHealthSource
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.data.repository.sync.HealthSyncer
import dev.baker272.vitals.data.repository.sync.SyncRunner
import java.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomDataEraserTest {
    private class FakeSettings(private val events: MutableList<String>) : SettingsStore {
        private val units = MutableStateFlow(UnitSystem.METRIC)
        override val unitSystem: Flow<UnitSystem> = units
        override val appLockEnabled: Flow<Boolean> = MutableStateFlow(true)

        override suspend fun setUnitSystem(unitSystem: UnitSystem) = Unit

        override val maxHeartRate: Flow<Double?> = MutableStateFlow(null)

        override suspend fun setAppLockEnabled(enabled: Boolean) = Unit

        override suspend fun setMaxHeartRate(bpm: Double?) = Unit

        override suspend fun clear() {
            events += "settings cleared"
        }
    }

    private class RecordingScheduler(private val events: MutableList<String>) : SyncScheduler {
        override suspend fun schedule() = Unit

        override suspend fun cancelAndAwait() {
            events += "sync cancelled"
        }
    }

    private val db =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VitalsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val events = mutableListOf<String>()
    private val fake = FakeHealthSource(SyntheticDatasets.empty())

    @After
    fun close() = db.close()

    private fun runnerOver(source: HealthSource) = SyncRunner(source, HealthSyncer(source, db, Clock.systemUTC()))

    @Test
    fun eraseAllCancelsSyncThenEmptiesTheCacheAndClearsSettings() = runTest {
        db.dailyTotalDao().upsert(listOf(DailyTotalEntity("hc", "steps", 100L, 1.0, 0L)))
        assertThat(db.dailyTotalDao().observeMetricsWithData().first()).isNotEmpty()

        RoomDataEraser(db, FakeSettings(events), RecordingScheduler(events), runnerOver(fake)).eraseAll()

        assertThat(db.dailyTotalDao().observeMetricsWithData().first()).isEmpty()
        assertThat(events).containsExactly("sync cancelled", "settings cleared").inOrder()
    }

    @Test
    fun eraseAllWaitsForARunningSyncToFinish() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slowSource =
            object : HealthSource by fake {
                override suspend fun availability(): SourceAvailability {
                    gate.await()
                    return SourceAvailability.UNAVAILABLE
                }
            }
        val runner = runnerOver(slowSource)
        db.dailyTotalDao().upsert(listOf(DailyTotalEntity("hc", "steps", 100L, 1.0, 0L)))
        val sync = launch { runner.run() }
        runCurrent()

        val erase = launch { RoomDataEraser(db, FakeSettings(events), RecordingScheduler(events), runner).eraseAll() }
        runCurrent()

        assertThat(erase.isCompleted).isFalse()
        assertThat(db.dailyTotalDao().observeMetricsWithData().first()).isNotEmpty()

        gate.complete(Unit)
        sync.join()
        erase.join()

        assertThat(db.dailyTotalDao().observeMetricsWithData().first()).isEmpty()
        assertThat(events).containsExactly("sync cancelled", "settings cleared").inOrder()
    }
}
