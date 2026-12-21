package dev.baker272.vitals.feature.workouts

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
import dev.baker272.vitals.core.testing.FakeHealthRepository
import dev.baker272.vitals.core.testing.FakeSettingsStore
import dev.baker272.vitals.core.testing.SyntheticDatasets
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutsViewModelTest {
    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val clock = Clock.fixed(SyntheticDatasets.DEFAULT_END.atTime(20, 0).toInstant(offset), offset)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        repository: FakeHealthRepository = FakeHealthRepository(),
        state: SavedStateHandle = SavedStateHandle(),
        settings: FakeSettingsStore = FakeSettingsStore()
    ) = WorkoutsViewModel(state, repository, settings, clock)

    private suspend fun WorkoutsViewModel.loaded() = uiState.first { it != WorkoutsUiState.Loading }

    @Test
    fun `loads workouts newest first from the cache`() = runTest {
        val state = viewModel().loaded() as WorkoutsUiState.Ready
        assertThat(state.days).isNotEmpty()
        assertThat(state.detailOpen).isFalse()
    }

    @Test
    fun `opening and closing a workout is kept in saved state`() = runTest {
        val saved = SavedStateHandle()
        val vm = viewModel(state = saved)
        val second = (vm.loaded() as WorkoutsUiState.Ready).days.flatMap { it.workouts }[1].id
        vm.open(second)
        assertThat(saved.get<String>("selected")).isEqualTo(second)
        val open = vm.uiState.first { it is WorkoutsUiState.Ready && it.detailOpen } as WorkoutsUiState.Ready
        assertThat(open.selected.id).isEqualTo(second)
        vm.close()
        assertThat((vm.uiState.first { it is WorkoutsUiState.Ready && !it.detailOpen } as WorkoutsUiState.Ready).detailOpen).isFalse()
    }

    @Test
    fun `an empty cache shows the empty state`() = runTest {
        assertThat(viewModel(FakeHealthRepository(dataset = SyntheticDatasets.empty())).loaded()).isEqualTo(WorkoutsUiState.Empty)
    }

    @Test
    fun `distances follow the unit setting`() = runTest {
        suspend fun distances(settings: FakeSettingsStore) =
            (viewModel(settings = settings).loaded() as WorkoutsUiState.Ready).days.flatMap { it.workouts }.mapNotNull { it.distance }

        assertThat(distances(FakeSettingsStore()).all { it.endsWith(" mi") }).isTrue()
        assertThat(distances(FakeSettingsStore(UnitSystem.METRIC)).all { it.endsWith(" km") }).isTrue()
    }

    @Test
    fun `shows not permitted when workouts are not allowed in Health Connect`() = runTest {
        val repository = FakeHealthRepository()
        repository.workoutsGranted.value = false

        assertThat(viewModel(repository).loaded()).isEqualTo(WorkoutsUiState.NotPermitted)
    }

    @Test
    fun `heart rate for the shown workout reaches the detail`() = runTest {
        val repository = FakeHealthRepository()
        repository.workoutHeartRate.value = (0..20).map { WorkoutHeartRatePoint(Duration.ofSeconds(it * 10L), 100.0 + it) }

        val state = viewModel(repository).loaded() as WorkoutsUiState.Ready

        assertThat(state.selected.heartRate).isNotNull()
    }

    @Test
    fun `no readings means no heart rate section`() = runTest {
        assertThat((viewModel().loaded() as WorkoutsUiState.Ready).selected.heartRate).isNull()
    }

    private suspend fun heartRateWith(settings: FakeSettingsStore): WorkoutHeartRate {
        val repository = FakeHealthRepository()
        repository.workoutHeartRate.value = (0..20).map { WorkoutHeartRatePoint(Duration.ofSeconds(it * 10L), 100.0 + it) }
        val state = viewModel(repository, settings = settings).loaded() as WorkoutsUiState.Ready
        return requireNotNull(state.selected.heartRate)
    }

    @Test
    fun `an owner max heart rate turns the bands into zones`() = runTest {
        val heartRate = heartRateWith(FakeSettingsStore(maxHeartRate = 190.0))
        assertThat(heartRate.byZones).isTrue()
        assertThat(heartRate.zones.slices.map { it.label }).contains("Zone 1")
    }

    @Test
    fun `without a max heart rate the bands are plain bpm ranges`() = runTest {
        val heartRate = heartRateWith(FakeSettingsStore())
        assertThat(heartRate.byZones).isFalse()
        assertThat(heartRate.zones.slices.map { it.label }).doesNotContain("Zone 1")
    }
}
