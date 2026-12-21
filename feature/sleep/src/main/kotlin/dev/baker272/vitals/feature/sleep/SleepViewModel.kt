package dev.baker272.vitals.feature.sleep

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Reads sleep from the cache. The chosen night and trend range live in [SavedStateHandle], so fold, unfold, rotation and
 * process death keep them. Units are US until settings provides a switch (decision D3).
 */
@HiltViewModel
class SleepViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: HealthRepository,
    private val clock: Clock
) : ViewModel() {
    private val pull = PullRefresh(repository, viewModelScope)

    /** True while a pull to refresh is waiting on a sync. */
    val isRefreshing: StateFlow<Boolean> = pull.isRefreshing

    /** Pull to refresh: syncs now and keeps [isRefreshing] up until the sync ends. */
    fun refresh() = pull.refresh()

    /** The trend range selected. */
    val range: StateFlow<SleepRange> = savedState.getStateFlow(RANGE_KEY, SleepRange.WEEK.name)
        .map { SleepRange.valueOf(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SleepRange.WEEK)

    private val selectedNight: StateFlow<String?> = savedState.getStateFlow<String?>(NIGHT_KEY, null)

    /** Current state of the screen. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SleepUiState> = repository.observeAvailability()
        .flatMapLatest { availability ->
            if (availability[MetricId.SLEEP_DURATION] == MetricAvailability.PERMISSION_MISSING) {
                flowOf(SleepUiState.PermissionMissing)
            } else {
                content()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SleepUiState.Loading)

    /** Selects a night from the picker. */
    fun selectNight(id: String) {
        savedState[NIGHT_KEY] = id
    }

    /** Selects the trend range. */
    fun selectRange(value: SleepRange) {
        savedState[RANGE_KEY] = value.name
    }

    private fun content(): Flow<SleepUiState> {
        val today = LocalDate.now(clock)
        val window = today.minusDays(WINDOW_DAYS - 1L)..today
        val builder = SleepContentBuilder(today, ValueText(UnitSystem.US, Locale.getDefault()), Locale.getDefault())
        return combine(
            repository.observeSleepSessions(window),
            repository.observeDailySeries(MetricId.SLEEP_DURATION, window),
            repository.syncStatus,
            selectedNight,
            range
        ) { sessions, series, sync, night, range ->
            val updated = TimeText.sinceUpdate(sync.lastSuccess, clock.instant(), clock.zone).orEmpty()
            builder.build(sessions, series, night, range, updated)
        }
    }

    private companion object {
        const val RANGE_KEY = "range"
        const val NIGHT_KEY = "night"
        const val WINDOW_DAYS = 60
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
