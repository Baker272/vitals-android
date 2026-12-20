package dev.baker272.vitals.feature.settings.home

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.testing.FakeHealthRepository
import dev.baker272.vitals.data.repository.DataEraser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private class FakeSettings : SettingsStore {
        val units = MutableStateFlow(UnitSystem.US)
        val lock = MutableStateFlow(false)
        override val unitSystem: Flow<UnitSystem> = units
        override val appLockEnabled: Flow<Boolean> = lock

        override suspend fun setUnitSystem(unitSystem: UnitSystem) {
            units.value = unitSystem
        }

        override suspend fun setAppLockEnabled(enabled: Boolean) {
            lock.value = enabled
        }

        override suspend fun clear() {
            units.value = UnitSystem.US
            lock.value = false
        }
    }

    private class FakeEraser(private val settings: FakeSettings) : DataEraser {
        var erased = 0

        override suspend fun eraseAll() {
            erased++
            settings.clear()
        }
    }

    private val settings = FakeSettings()
    private val eraser = FakeEraser(settings)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun startsWithUsUnitsAndLockOff() = runTest {
        val state = SettingsViewModel(settings, eraser, FakeHealthRepository()).uiState.first()

        assertThat(state).isEqualTo(SettingsUiState(UnitSystem.US, appLockEnabled = false))
    }

    @Test
    fun changesAreSavedAndShown() = runTest {
        val viewModel = SettingsViewModel(settings, eraser, FakeHealthRepository())

        viewModel.setUnitSystem(UnitSystem.METRIC)
        viewModel.setAppLockEnabled(true)

        assertThat(settings.units.value).isEqualTo(UnitSystem.METRIC)
        assertThat(settings.lock.value).isTrue()
        assertThat(viewModel.uiState.first { it.appLockEnabled }.unitSystem).isEqualTo(UnitSystem.METRIC)
    }

    @Test
    fun deleteAllDataErasesThenReportsDone() = runTest {
        val viewModel = SettingsViewModel(settings, eraser, FakeHealthRepository())
        viewModel.setUnitSystem(UnitSystem.METRIC)
        var done = 0

        viewModel.deleteAllData { done++ }

        assertThat(eraser.erased).isEqualTo(1)
        assertThat(done).isEqualTo(1)
        assertThat(settings.units.value).isEqualTo(UnitSystem.US)
    }
}
