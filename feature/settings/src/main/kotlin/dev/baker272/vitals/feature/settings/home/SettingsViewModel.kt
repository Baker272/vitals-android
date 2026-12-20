package dev.baker272.vitals.feature.settings.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.data.repository.DataEraser
import dev.baker272.vitals.data.repository.HealthRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the settings screen shows. */
data class SettingsUiState(
    val unitSystem: UnitSystem = UnitSystem.US,
    val appLockEnabled: Boolean = false,
    val samsungShown: Boolean = false,
    /** The owner's max heart rate in bpm, or null while unset. */
    val maxHeartRate: Int? = null,
    /** Highest workout heart rate of the last 30 days, offered only as a suggestion the owner must confirm. Null if none. */
    val suggestedMaxHeartRate: Int? = null
)

/** Reads and changes settings, and deletes all app data on request. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val eraser: DataEraser,
    repository: HealthRepository,
    clock: Clock
) : ViewModel() {
    private val samsungShown = repository.extraMetrics.isNotEmpty()
    private val suggestion =
        LocalDate.now(clock).let { today ->
            repository.observeWorkouts(today.minusDays(SUGGESTION_DAYS - 1L)..today)
                .map { workouts ->
                    workouts.mapNotNull { it.maxHeartRate }.maxOrNull()?.roundToInt()?.takeIf { it in VALID_MAX_HEART_RATE }
                }
        }

    /** Current settings. */
    val uiState: StateFlow<SettingsUiState> =
        combine(settings.unitSystem, settings.appLockEnabled, settings.maxHeartRate, suggestion) { units, lock, maxHr, suggested ->
            SettingsUiState(units, lock, samsungShown, maxHr?.roundToInt(), suggested)
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState(samsungShown = samsungShown))

    fun setUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch { settings.setUnitSystem(unitSystem) }
    }

    /** Saves [bpm], or clears it when null. A value outside [VALID_MAX_HEART_RATE] is ignored. */
    fun setMaxHeartRate(bpm: Int?) {
        if (bpm != null && bpm !in VALID_MAX_HEART_RATE) return
        viewModelScope.launch { settings.setMaxHeartRate(bpm?.toDouble()) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setAppLockEnabled(enabled) }
    }

    /** Erases the cache and settings, then calls [onDone] so the app can restart at the welcome screen. */
    fun deleteAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            eraser.eraseAll()
            onDone()
        }
    }

    companion object {
        /** Beats per minute a typed max heart rate may take. */
        val VALID_MAX_HEART_RATE = 100..230

        private const val SUGGESTION_DAYS = 30
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
