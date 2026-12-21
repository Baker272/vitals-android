package dev.baker272.vitals.feature.metric

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.model.HeartRateBucket
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.core.testing.FakeHealthRepository
import dev.baker272.vitals.core.testing.FakeSettingsStore
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.core.testing.TIER2_METRICS
import dev.baker272.vitals.core.testing.withTier2Metrics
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
class MetricDetailViewModelTest {
    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val clock = Clock.fixed(SyntheticDatasets.DEFAULT_END.atTime(20, 0).toInstant(offset), offset)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        key: String,
        repository: FakeHealthRepository = FakeHealthRepository(),
        state: SavedStateHandle? = null,
        settings: FakeSettingsStore = FakeSettingsStore()
    ) = MetricDetailViewModel(state ?: SavedStateHandle(mapOf("key" to key)), repository, settings, clock)

    private suspend fun MetricDetailViewModel.loaded() = uiState.first { it != MetricUiState.Loading }

    @Test
    fun `week is the default range and steps load from the cache`() = runTest {
        val vm = viewModel("steps")
        assertThat(vm.range.value).isEqualTo(MetricRange.WEEK)
        val content = (vm.loaded() as MetricUiState.Ready).content
        assertThat(content.metric).isEqualTo(MetricId.STEPS)
        assertThat(content.chart?.points).hasSize(7)
    }

    @Test
    fun `choosing a range is kept in saved state and changes the chart`() = runTest {
        val saved = SavedStateHandle(mapOf("key" to "steps"))
        val vm = viewModel("steps", state = saved)
        vm.selectRange(MetricRange.MONTH)
        assertThat(saved.get<String>("range")).isEqualTo("MONTH")
        val content = (
            vm.uiState.first {
                it is MetricUiState.Ready && it.content.range == MetricRange.MONTH
            } as MetricUiState.Ready
            ).content
        assertThat(content.chart?.points).hasSize(30)
    }

    @Test
    fun `paging steps back by the range and never past today`() = runTest {
        val saved = SavedStateHandle(mapOf("key" to "steps"))
        val vm = viewModel("steps", state = saved)
        assertThat(vm.period.value.canGoNext).isFalse()
        vm.nextPeriod()
        assertThat(saved.get<Int>("daysBack")).isEqualTo(0)
        vm.previousPeriod()
        assertThat(saved.get<Int>("daysBack")).isEqualTo(7)
        assertThat(vm.period.value.canGoNext).isTrue()
        vm.nextPeriod()
        assertThat(saved.get<Int>("daysBack")).isEqualTo(0)
    }

    @Test
    fun `choosing a range returns to the latest period`() = runTest {
        val saved = SavedStateHandle(mapOf("key" to "steps"))
        val vm = viewModel("steps", state = saved)
        vm.previousPeriod()
        vm.selectRange(MetricRange.MONTH)
        assertThat(saved.get<Int>("daysBack")).isEqualTo(0)
    }

    @Test
    fun `an unknown key shows the unknown state`() = runTest {
        assertThat(viewModel("not_a_metric").loaded()).isEqualTo(MetricUiState.UnknownMetric)
    }

    @Test
    fun `a revoked permission degrades quietly`() = runTest {
        val repository = FakeHealthRepository(granted = MetricId.entries.toSet() - MetricId.STEPS)
        assertThat(viewModel("steps", repository).loaded()).isInstanceOf(MetricUiState.PermissionMissing::class.java)
    }

    @Test
    fun `an empty cache shows the no data state`() = runTest {
        val repository = FakeHealthRepository(dataset = SyntheticDatasets.empty())
        assertThat(viewModel("steps", repository).loaded()).isInstanceOf(MetricUiState.NoData::class.java)
    }

    @Test
    fun `distance headline follows the unit setting`() = runTest {
        suspend fun unitOf(settings: FakeSettingsStore) =
            ((viewModel("distance", settings = settings).loaded()) as MetricUiState.Ready).content.headline.value.unit

        assertThat(unitOf(FakeSettingsStore())).isEqualTo("mi")
        assertThat(unitOf(FakeSettingsStore(UnitSystem.METRIC))).isEqualTo("km")
    }

    @Test
    fun `Samsung only metrics are unknown while Tier 2 is off`() = runTest {
        val repository = FakeHealthRepository(SyntheticDatasets.normal().withTier2Metrics())
        TIER2_METRICS.forEach { metric ->
            assertThat(viewModel(metric.key, repository).loaded()).isEqualTo(MetricUiState.UnknownMetric)
        }
    }

    @Test
    fun `Samsung only metrics load while Tier 2 is on`() = runTest {
        val repository = FakeHealthRepository(SyntheticDatasets.normal().withTier2Metrics(), extraMetrics = TIER2_METRICS)
        TIER2_METRICS.forEach { metric ->
            val state = viewModel(metric.key, repository).loaded()
            assertThat(state).isInstanceOf(MetricUiState.Ready::class.java)
        }
    }

    @Test
    fun `skin temperature loads as a difference in the delta unit`() = runTest {
        val repository = FakeHealthRepository(SyntheticDatasets.normal().withTier2Metrics(), extraMetrics = TIER2_METRICS)
        val content = (viewModel("skin_temperature", repository).loaded() as MetricUiState.Ready).content
        assertThat(content.unit).isEqualTo(MetricUnit.DEGREES_CELSIUS_DELTA)
        assertThat(content.headline.value.text).matches("[+-]?[0-9]+\\.[0-9] °F")
    }

    private suspend fun heartRateDonutLabels(settings: FakeSettingsStore): List<String> {
        val repository = FakeHealthRepository()
        val day = SyntheticDatasets.DEFAULT_END
        repository.heartRateBuckets.value = mapOf(day to listOf(HeartRateBucket(60, 3_600), HeartRateBucket(120, 1_800)))
        val state = SavedStateHandle(mapOf("key" to "heart_rate", "range" to "DAY"))
        val content = (viewModel("heart_rate", repository, state, settings).loaded() as MetricUiState.Ready).content
        return (content.dayChart as DayChart.Donut).content.slices.map { it.label }
    }

    @Test
    fun `the heart rate day donut shows zones once the owner sets a max heart rate`() = runTest {
        assertThat(heartRateDonutLabels(FakeSettingsStore(maxHeartRate = 190.0))).contains("Zone 1")
    }

    @Test
    fun `the heart rate day donut shows plain bpm bands without a max heart rate`() = runTest {
        val labels = heartRateDonutLabels(FakeSettingsStore())
        assertThat(labels.none { it.startsWith("Zone") }).isTrue()
        assertThat(labels.any { it.endsWith("bpm") || it.endsWith("bpm and up") }).isTrue()
    }
}
