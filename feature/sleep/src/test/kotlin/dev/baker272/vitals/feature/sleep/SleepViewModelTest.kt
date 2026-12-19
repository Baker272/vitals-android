package dev.baker272.vitals.feature.sleep

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.testing.FakeHealthRepository
import dev.baker272.vitals.core.testing.SyntheticDatasets
import java.time.Clock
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
class SleepViewModelTest {
    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val clock = Clock.fixed(SyntheticDatasets.DEFAULT_END.atTime(20, 0).toInstant(offset), offset)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(repository: FakeHealthRepository = FakeHealthRepository(), state: SavedStateHandle = SavedStateHandle()) =
        SleepViewModel(state, repository, clock)

    private suspend fun SleepViewModel.loaded() = uiState.first { it != SleepUiState.Loading }

    @Test
    fun `loads last night from the cache`() = runTest {
        val content = (viewModel().loaded() as SleepUiState.Ready).content
        assertThat(content.night.isLastNight).isTrue()
        assertThat(content.nights).isNotEmpty()
    }

    @Test
    fun `choosing a night and a range is kept in saved state`() = runTest {
        val saved = SavedStateHandle()
        val vm = viewModel(state = saved)
        val earlier = (vm.loaded() as SleepUiState.Ready).content.nights[3].id
        vm.selectNight(earlier)
        vm.selectRange(SleepRange.MONTH)
        assertThat(saved.get<String>("night")).isEqualTo(earlier)
        assertThat(saved.get<String>("range")).isEqualTo("MONTH")
        val content = (vm.uiState.first { it is SleepUiState.Ready && it.content.night.id == earlier } as SleepUiState.Ready).content
        assertThat(content.night.isLastNight).isFalse()
    }

    @Test
    fun `a revoked permission degrades quietly`() = runTest {
        val repository = FakeHealthRepository(granted = MetricId.entries.toSet() - MetricId.SLEEP_DURATION)
        assertThat(viewModel(repository).loaded()).isEqualTo(SleepUiState.PermissionMissing)
    }

    @Test
    fun `an empty cache shows the no data state`() = runTest {
        assertThat(viewModel(FakeHealthRepository(dataset = SyntheticDatasets.empty())).loaded()).isEqualTo(SleepUiState.NoData)
    }
}
