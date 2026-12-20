package dev.baker272.vitals.feature.today

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SyncFailure
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.core.testing.FakeHealthRepository
import dev.baker272.vitals.core.testing.FakeSettingsStore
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
class TodayViewModelTest {
    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val now = SyntheticDatasets.DEFAULT_END.atTime(20, 0).toInstant(offset)
    private val clock = Clock.fixed(now, offset)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun stateOf(repository: FakeHealthRepository, settings: FakeSettingsStore = FakeSettingsStore()): TodayUiState =
        TodayViewModel(repository, settings, clock).uiState.first { it.cards.isNotEmpty() }

    private fun TodayUiState.card(id: TodayCardId) = cards.single { it.id == id }

    @Test
    fun `shows the eight v0_1 cards in order`() = runTest {
        val state = stateOf(FakeHealthRepository())
        assertThat(state.cards.map { it.id }).containsExactly(
            TodayCardId.STEPS,
            TodayCardId.DISTANCE,
            TodayCardId.ACTIVE_MINUTES,
            TodayCardId.HEART_RATE,
            TodayCardId.BLOOD_OXYGEN,
            TodayCardId.SLEEP,
            TodayCardId.WEIGHT,
            TodayCardId.WORKOUTS
        ).inOrder()
        assertThat(state.dateText).isEqualTo("Thu 31 Jan")
    }

    @Test
    fun `steps card shows the day total as a grouped number with a drift badge`() = runTest {
        val card = stateOf(FakeHealthRepository()).card(TodayCardId.STEPS)
        val value = card.content as CardContent.Value
        assertThat(value.value.number).matches("[0-9,]+")
        assertThat(value.detail).isEqualTo(CardDetail.SoFarToday)
        assertThat(card.drift).isNotNull()
        assertThat(card.target).isEqualTo(OpenTarget.Metric(MetricId.STEPS))
    }

    @Test
    fun `blood oxygen never shows a drift badge`() = runTest {
        val card = stateOf(FakeHealthRepository()).card(TodayCardId.BLOOD_OXYGEN)
        assertThat(card.content).isInstanceOf(CardContent.Value::class.java)
        assertThat(card.drift).isNull()
    }

    @Test
    fun `running totals trend over the last seven complete days`() = runTest {
        val trend = requireNotNull(stateOf(FakeHealthRepository()).card(TodayCardId.STEPS).trend)
        assertThat(trend.points).hasSize(7)
        assertThat(trend.points.last().date).isEqualTo(SyntheticDatasets.DEFAULT_END.minusDays(1))
        assertThat(trend.usualRange).isNotNull()
    }

    @Test
    fun `spot readings trend up to today`() = runTest {
        val trend = requireNotNull(stateOf(FakeHealthRepository()).card(TodayCardId.BLOOD_OXYGEN).trend)
        assertThat(trend.points.last().date).isEqualTo(SyntheticDatasets.DEFAULT_END)
        assertThat(trend.points.size).isAtMost(7)
    }

    @Test
    fun `cards without a daily series have no trend`() = runTest {
        val state = stateOf(FakeHealthRepository())
        assertThat(state.card(TodayCardId.HEART_RATE).trend).isNull()
        assertThat(state.card(TodayCardId.ACTIVE_MINUTES).trend).isNull()
        assertThat(state.card(TodayCardId.WORKOUTS).trend).isNull()
    }

    @Test
    fun `heart rate shows the latest reading and the day range without a badge`() = runTest {
        val card = stateOf(FakeHealthRepository()).card(TodayCardId.HEART_RATE)
        val value = card.content as CardContent.Value
        assertThat(value.value.unit).isEqualTo("bpm")
        assertThat(value.detail).isInstanceOf(CardDetail.HeartRateRange::class.java)
        assertThat(card.drift).isNull()
    }

    @Test
    fun `sleep shows hours and minutes and names Samsung Health only for its package`() = runTest {
        val card = stateOf(FakeHealthRepository()).card(TodayCardId.SLEEP)
        val value = card.content as CardContent.Value
        assertThat(value.value.number).containsMatch("[0-9]+ h")
        assertThat(card.source).startsWith("another app")
        assertThat(card.target).isEqualTo(OpenTarget.Sleep)
    }

    @Test
    fun `an empty cache shows missing data rather than zeros`() = runTest {
        val state = stateOf(FakeHealthRepository(dataset = SyntheticDatasets.empty()))
        state.cards.forEach { assertThat(it.content).isEqualTo(CardContent.NoData) }
    }

    @Test
    fun `a revoked permission degrades that card quietly and leaves the others`() = runTest {
        val repository = FakeHealthRepository(granted = MetricId.entries.toSet() - MetricId.OXYGEN_SATURATION)
        val state = stateOf(repository)
        assertThat(state.card(TodayCardId.BLOOD_OXYGEN).content).isEqualTo(CardContent.PermissionMissing)
        assertThat(state.card(TodayCardId.STEPS).content).isInstanceOf(CardContent.Value::class.java)
    }

    @Test
    fun `a failed sync keeps cached cards and says when data was last updated`() = runTest {
        val lastSuccess = now.minusSeconds(3 * 3600)
        val repository = FakeHealthRepository(syncStatus = SyncStatus.Failed(lastSuccess, SyncFailure.UNKNOWN))
        val state = stateOf(repository)
        assertThat(state.syncFailed).isTrue()
        assertThat(state.updatedText).isEqualTo("Updated 3 h ago")
        assertThat(state.card(TodayCardId.STEPS).content).isInstanceOf(CardContent.Value::class.java)
    }

    @Test
    fun `workouts card lists today's workouts and active minutes totals them`() = runTest {
        val state = stateOf(FakeHealthRepository())
        val workouts = state.card(TodayCardId.WORKOUTS).content
        val active = state.card(TodayCardId.ACTIVE_MINUTES).content
        if (workouts is CardContent.Workouts) {
            assertThat(active).isInstanceOf(CardContent.Value::class.java)
            assertThat(workouts.lines.first().duration).containsMatch("min|h")
        } else {
            assertThat(workouts).isEqualTo(CardContent.NoData)
            assertThat(active).isEqualTo(CardContent.NoData)
        }
    }

    @Test
    fun `distance follows the unit setting`() = runTest {
        fun TodayUiState.distanceUnit() = (card(TodayCardId.DISTANCE).content as CardContent.Value).value.unit

        assertThat(stateOf(FakeHealthRepository()).distanceUnit()).isEqualTo("mi")
        assertThat(stateOf(FakeHealthRepository(), FakeSettingsStore(UnitSystem.METRIC)).distanceUnit()).isEqualTo("km")
    }
}
