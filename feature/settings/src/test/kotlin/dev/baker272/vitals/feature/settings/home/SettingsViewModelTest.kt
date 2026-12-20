package dev.baker272.vitals.feature.settings.home

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.testing.FakeHealthRepository
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.data.repository.DataEraser
import java.time.Clock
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
        val maxHr = MutableStateFlow<Double?>(null)
        override val unitSystem: Flow<UnitSystem> = units
        override val appLockEnabled: Flow<Boolean> = lock
        override val maxHeartRate: Flow<Double?> = maxHr

        override suspend fun setUnitSystem(unitSystem: UnitSystem) {
            units.value = unitSystem
        }

        override suspend fun setAppLockEnabled(enabled: Boolean) {
            lock.value = enabled
        }

        override suspend fun setMaxHeartRate(bpm: Double?) {
            maxHr.value = bpm
        }

        override suspend fun clear() {
            units.value = UnitSystem.US
            lock.value = false
            maxHr.value = null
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

    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val clock = Clock.fixed(SyntheticDatasets.DEFAULT_END.atTime(20, 0).toInstant(offset), offset)

    private fun viewModel(repository: FakeHealthRepository = FakeHealthRepository()) =
        SettingsViewModel(settings, eraser, repository, clock)

    private fun repositoryWithWorkoutMaxes(vararg maxes: Double?): FakeHealthRepository {
        val dataset = SyntheticDatasets.normal()
        val template = dataset.workouts.maxByOrNull { it.start.instant }!!
        val workouts = maxes.mapIndexed { i, max ->
            template.copy(
                sourceId = "w$i",
                start = template.start.copy(instant = template.start.instant.minusSeconds(i * 86_400L)),
                end = template.end.copy(instant = template.end.instant.minusSeconds(i * 86_400L)),
                maxHeartRate = max
            )
        }
        return FakeHealthRepository(dataset.copy(workouts = workouts))
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun startsWithUsUnitsAndLockOff() = runTest {
        val state = viewModel().uiState.first()

        assertThat(state).isEqualTo(SettingsUiState(UnitSystem.US, appLockEnabled = false, maxHeartRate = null))
    }

    @Test
    fun changesAreSavedAndShown() = runTest {
        val viewModel = viewModel()

        viewModel.setUnitSystem(UnitSystem.METRIC)
        viewModel.setAppLockEnabled(true)

        assertThat(settings.units.value).isEqualTo(UnitSystem.METRIC)
        assertThat(settings.lock.value).isTrue()
        assertThat(viewModel.uiState.first { it.appLockEnabled }.unitSystem).isEqualTo(UnitSystem.METRIC)
    }

    @Test
    fun deleteAllDataErasesThenReportsDone() = runTest {
        val viewModel = viewModel()
        viewModel.setUnitSystem(UnitSystem.METRIC)
        var done = 0

        viewModel.deleteAllData { done++ }

        assertThat(eraser.erased).isEqualTo(1)
        assertThat(done).isEqualTo(1)
        assertThat(settings.units.value).isEqualTo(UnitSystem.US)
    }

    @Test
    fun maxHeartRateIsUnsetByDefaultAndSavedWhenTyped() = runTest {
        val vm = viewModel()
        assertThat(vm.uiState.first().maxHeartRate).isNull()

        vm.setMaxHeartRate(185)

        assertThat(settings.maxHr.value).isEqualTo(185.0)
        assertThat(vm.uiState.first { it.maxHeartRate != null }.maxHeartRate).isEqualTo(185)
    }

    @Test
    fun outOfRangeMaxHeartRateIsIgnoredAndNullClears() = runTest {
        val vm = viewModel()
        vm.setMaxHeartRate(185)

        vm.setMaxHeartRate(40)
        vm.setMaxHeartRate(400)
        assertThat(settings.maxHr.value).isEqualTo(185.0)

        vm.setMaxHeartRate(null)
        assertThat(settings.maxHr.value).isNull()
    }

    @Test
    fun suggestionIsTheHighestWorkoutReadingAndNeverSavedByItself() = runTest {
        val vm = viewModel(repositoryWithWorkoutMaxes(168.4, 176.6, null))

        val state = vm.uiState.first { it.suggestedMaxHeartRate != null }

        assertThat(state.suggestedMaxHeartRate).isEqualTo(177)
        assertThat(state.maxHeartRate).isNull()
        assertThat(settings.maxHr.value).isNull()
    }

    @Test
    fun noSuggestionWithoutWorkoutHeartRate() = runTest {
        assertThat(viewModel(repositoryWithWorkoutMaxes(null)).uiState.first().suggestedMaxHeartRate).isNull()
    }

    @Test
    fun deleteAllDataClearsMaxHeartRate() = runTest {
        val vm = viewModel()
        vm.setMaxHeartRate(185)

        vm.deleteAllData {}

        assertThat(settings.maxHr.value).isNull()
    }
}
