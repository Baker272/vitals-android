package dev.baker272.vitals.feature.settings.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.data.repository.DataEraser
import dev.baker272.vitals.data.repository.HealthRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the settings screen shows. */
data class SettingsUiState(
    val unitSystem: UnitSystem = UnitSystem.US,
    val appLockEnabled: Boolean = false,
    val samsungShown: Boolean = false
)

/** Reads and changes settings, and deletes all app data on request. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val eraser: DataEraser,
    repository: HealthRepository
) : ViewModel() {
    private val samsungShown = repository.extraMetrics.isNotEmpty()

    /** Current settings. */
    val uiState: StateFlow<SettingsUiState> =
        combine(settings.unitSystem, settings.appLockEnabled) { units, lock -> SettingsUiState(units, lock, samsungShown) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState(samsungShown = samsungShown))

    fun setUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch { settings.setUnitSystem(unitSystem) }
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

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
