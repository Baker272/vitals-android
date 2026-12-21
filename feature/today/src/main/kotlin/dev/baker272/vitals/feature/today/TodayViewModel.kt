package dev.baker272.vitals.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SyncStatus
import dev.baker272.vitals.data.repository.HealthRepository
import dev.baker272.vitals.data.repository.PullRefresh
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Reads Today's cards from the cache only. A failed sync never blanks the screen: cards keep their cached values and the
 * header says when the data was last updated.
 *
 * Values follow the owner's unit choice from settings (US by default, decision D3).
 */
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: HealthRepository,
    private val settings: SettingsStore,
    private val clock: Clock
) : ViewModel() {
    private val pull = PullRefresh(repository, viewModelScope)

    /** True while a pull to refresh is waiting on a sync. */
    val isRefreshing: StateFlow<Boolean> = pull.isRefreshing

    /** Pull to refresh: syncs now and keeps [isRefreshing] up until the sync ends. */
    fun refresh() = pull.refresh()

    /** Current state of the screen. */
    val uiState: StateFlow<TodayUiState> =
        build().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TodayUiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun build(): Flow<TodayUiState> = combine(
        repository.observeAvailability(),
        repository.syncStatus,
        settings.unitSystem,
        ::Triple
    ).flatMapLatest { (availability, sync, units) ->
        val today = LocalDate.now(clock)
        val cards = TodayCards(today, ValueText(units, Locale.getDefault()), Locale.getDefault())
        cardFlows(today, cards, availability).let { flows ->
            combine(flows) { it.toList() }.map { list ->
                TodayUiState(
                    dateText = TimeText.day(today),
                    updatedText = TimeText.lastUpdated(sync.lastSuccess, clock.instant(), clock.zone),
                    syncFailed = sync is SyncStatus.Failed,
                    cards = list
                )
            }
        }
    }

    private fun cardFlows(today: LocalDate, cards: TodayCards, availability: Map<MetricId, MetricAvailability>): List<Flow<TodayCard>> {
        val window = today.minusDays(WINDOW_DAYS - 1L)..today
        val todayOnly = today..today
        val recent = today.minusDays(SLEEP_LOOKBACK_DAYS)..today
        fun series(metric: MetricId) = repository.observeDailySeries(metric, window)

        return listOf(
            series(MetricId.STEPS).map { cards.total(TodayCardId.STEPS, MetricId.STEPS, it, availability[MetricId.STEPS]) },
            series(MetricId.DISTANCE).map { cards.total(TodayCardId.DISTANCE, MetricId.DISTANCE, it, availability[MetricId.DISTANCE]) },
            activeMinutes(cards, availability, todayOnly),
            combine(
                repository.observeMeasurements(MetricId.HEART_RATE, todayOnly),
                repository.observeDailySeries(MetricId.HEART_RATE, todayOnly)
            ) { readings, day -> cards.heartRate(readings, day, availability[MetricId.HEART_RATE]) },
            spot(cards, MetricId.OXYGEN_SATURATION, availability, showDrift = false),
            combine(repository.observeSleepSessions(recent), series(MetricId.SLEEP_DURATION)) { sessions, series ->
                cards.sleep(sessions.lastOrNull(), series, availability[MetricId.SLEEP_DURATION])
            },
            spot(cards, MetricId.WEIGHT, availability, showDrift = true),
            repository.observeWorkouts(todayOnly).map(cards::workouts)
        ) + tier2Cards(cards, availability)
    }

    /**
     * One "Active minutes" card. With Samsung Health on it is Samsung's active time, which counts casual movement. Without it the
     * card totals today's workouts and is named for that.
     */
    private fun activeMinutes(cards: TodayCards, availability: Map<MetricId, MetricAvailability>, todayOnly: ClosedRange<LocalDate>) =
        if (MetricId.ACTIVE_TIME in repository.extraMetrics) {
            samsungTotal(cards, availability, TodayCardId.ACTIVE_TIME, MetricId.ACTIVE_TIME)
        } else {
            combine(repository.observeWorkouts(todayOnly), repository.observeWorkoutsAllowed(), cards::activeMinutes)
        }

    private fun samsungTotal(
        cards: TodayCards,
        availability: Map<MetricId, MetricAvailability>,
        id: TodayCardId,
        metric: MetricId
    ): Flow<TodayCard> {
        val today = LocalDate.now(clock)
        val window = today.minusDays(WINDOW_DAYS - 1L)..today
        return combine(
            repository.observeDailySeries(metric, window),
            repository.observeMeasurements(metric, today..today)
        ) { series, readings ->
            cards.total(id, metric, series, availability[metric], OriginText.describeAll(readings.map { it.origin }.distinct()))
        }
    }

    /**
     * Cards for metrics only an extra source (Samsung Health, Tier 2) provides. With the tier off [HealthRepository.extraMetrics]
     * is empty, so no card, no placeholder and no permission prompt appears for data the app cannot read.
     */
    private fun tier2Cards(cards: TodayCards, availability: Map<MetricId, MetricAvailability>): List<Flow<TodayCard>> {
        val extra = repository.extraMetrics
        return listOfNotNull(
            if (MetricId.FLOORS_CLIMBED in
                extra
            ) {
                samsungTotal(cards, availability, TodayCardId.FLOORS_CLIMBED, MetricId.FLOORS_CLIMBED)
            } else {
                null
            },
            if (MetricId.ENERGY_SCORE in extra) spot(cards, MetricId.ENERGY_SCORE, availability, showDrift = false) else null,
            if (MetricId.SLEEP_SCORE in extra) spot(cards, MetricId.SLEEP_SCORE, availability, showDrift = false) else null,
            if (MetricId.SKIN_TEMPERATURE in extra) skinTemperature(cards, availability) else null
        )
    }

    private fun skinTemperature(cards: TodayCards, availability: Map<MetricId, MetricAvailability>): Flow<TodayCard> {
        val today = LocalDate.now(clock)
        val window = today.minusDays(WINDOW_DAYS - 1L)..today
        return combine(
            repository.observeDailySeries(MetricId.SKIN_TEMPERATURE, window),
            repository.observeMeasurements(MetricId.SKIN_TEMPERATURE, window)
        ) { series, readings ->
            cards.skinTemperature(series, readings.lastOrNull()?.origin, availability[MetricId.SKIN_TEMPERATURE])
        }
    }

    /** Blood oxygen gets no usual-range badge: no thresholds, no colors that read as alarms. Weight does. */
    private fun spot(
        cards: TodayCards,
        metric: MetricId,
        availability: Map<MetricId, MetricAvailability>,
        showDrift: Boolean
    ): Flow<TodayCard> {
        val today = LocalDate.now(clock)
        val window = today.minusDays(WINDOW_DAYS - 1L)..today
        return combine(
            repository.observeDailySeries(metric, window),
            repository.observeMeasurements(metric, window)
        ) { series, readings ->
            cards.spot(metric, series, readings.lastOrNull()?.origin, availability[metric], showDrift)
        }
    }

    private companion object {
        /** Long enough for the longest baseline window (eight weeks) plus a few days. */
        const val WINDOW_DAYS = 60
        const val SLEEP_LOOKBACK_DAYS = 2L
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
