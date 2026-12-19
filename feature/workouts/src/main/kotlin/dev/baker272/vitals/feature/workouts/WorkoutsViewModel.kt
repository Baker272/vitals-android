package dev.baker272.vitals.feature.workouts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.data.repository.HealthRepository
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Reads workouts from the cache. The opened workout lives in [SavedStateHandle], so fold, unfold, rotation and process
 * death keep it. Units are US until settings provides a switch (decision D3).
 */
@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    repository: HealthRepository,
    private val clock: Clock
) : ViewModel() {
    private val selectedId: StateFlow<String?> = savedState.getStateFlow<String?>(SELECTED_KEY, null)

    /** Current state of the screen. */
    val uiState: StateFlow<WorkoutsUiState> = run {
        val today = LocalDate.now(clock)
        val builder = WorkoutsBuilder(today, ValueText(UnitSystem.US, Locale.getDefault()), Locale.getDefault())
        combine(
            repository.observeWorkouts(today.minusDays(WINDOW_DAYS - 1L)..today),
            repository.syncStatus,
            selectedId
        ) { workouts, sync, selected ->
            val updated = TimeText.sinceUpdate(sync.lastSuccess, clock.instant(), clock.zone).orEmpty()
            builder.build(workouts, selected, updated)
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
