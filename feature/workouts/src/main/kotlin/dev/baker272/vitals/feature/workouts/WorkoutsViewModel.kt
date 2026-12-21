package dev.baker272.vitals.feature.workouts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.data.repository.HealthRepository
import dev.baker272.vitals.data.repository.PullRefresh
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * Reads workouts from the cache. The opened workout lives in [SavedStateHandle], so fold, unfold, rotation and process
 * death keep it. Units are US until settings provides a switch (decision D3).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: HealthRepository,
    settings: SettingsStore,
    private val clock: Clock
) : ViewModel() {
    private val selectedId: StateFlow<String?> = savedState.getStateFlow<String?>(SELECTED_KEY, null)

    private val pull = PullRefresh(repository, viewModelScope)

    /** True while a pull to refresh is waiting on a sync. */
    val isRefreshing: StateFlow<Boolean> = pull.isRefreshing

    /** Pull to refresh: syncs now and keeps [isRefreshing] up until the sync ends. */
    fun refresh() = pull.refresh()

    /** Current state of the screen. */
    val uiState: StateFlow<WorkoutsUiState> = run {
        val today = LocalDate.now(clock)
        val workouts = repository.observeWorkouts(today.minusDays(WINDOW_DAYS - 1L)..today)
        // Readings follow the workout the detail pane shows: the chosen one, or the newest when nothing is chosen.
        val heartRate = combine(workouts, selectedId) { list, selected ->
            (list.firstOrNull { it.sourceId == selected } ?: list.firstOrNull())?.sourceId
        }.distinctUntilChanged().flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeWorkoutHeartRate(id)
        }
        combine(
            workouts,
            repository.syncStatus,
            selectedId,
            combine(settings.unitSystem, repository.observeWorkoutsAllowed(), settings.maxHeartRate, ::Triple),
            heartRate
        ) { list, sync, selected, (units, allowed, maxHeartRate), readings ->
            val builder = WorkoutsBuilder(today, ValueText(units, Locale.getDefault()), Locale.getDefault())
            val updated = TimeText.sinceUpdate(sync.lastSuccess, clock.instant(), clock.zone).orEmpty()
            builder.build(list, selected, updated, allowed, readings, maxHeartRate)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), WorkoutsUiState.Loading)
    }

    /** Opens a workout from the list. */
    fun open(id: String) {
        savedState[SELECTED_KEY] = id
    }

    /** Closes the detail and returns to the list. */
    fun close() {
        savedState[SELECTED_KEY] = null
    }

    private companion object {
        const val SELECTED_KEY = "selected"
        const val WINDOW_DAYS = 90
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
