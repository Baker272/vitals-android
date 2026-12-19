package dev.baker272.vitals.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.entity.DailyTotalEntity
import dev.baker272.vitals.core.datastore.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomDataEraserTest {
    private class FakeSettings : SettingsStore {
        var cleared = 0
        private val units = MutableStateFlow(UnitSystem.METRIC)
        override val unitSystem: Flow<UnitSystem> = units
        override val appLockEnabled: Flow<Boolean> = MutableStateFlow(true)

        override suspend fun setUnitSystem(unitSystem: UnitSystem) = Unit

        override suspend fun setAppLockEnabled(enabled: Boolean) = Unit

        override suspend fun clear() {
            cleared++
        }
    }

    private val db =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VitalsDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    @After
    fun close() = db.close()

    @Test
    fun eraseAllEmptiesTheCacheAndClearsSettings() = runTest {
        val settings = FakeSettings()
        db.dailyTotalDao().upsert(listOf(DailyTotalEntity("hc", "steps", 100L, 1.0, 0L)))
        assertThat(db.dailyTotalDao().observeMetricsWithData().first()).isNotEmpty()

        RoomDataEraser(db, settings).eraseAll()

        assertThat(db.dailyTotalDao().observeMetricsWithData().first()).isEmpty()
        assertThat(settings.cleared).isEqualTo(1)
    }
}
