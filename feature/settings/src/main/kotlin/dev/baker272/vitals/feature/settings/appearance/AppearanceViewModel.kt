package dev.baker272.vitals.feature.settings.appearance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.ThemeMode
import dev.baker272.vitals.core.common.ThemePalette
import dev.baker272.vitals.core.datastore.AppearanceStore
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The current look of the app. */
data class AppearanceUiState(val mode: ThemeMode = ThemeMode.SYSTEM, val palette: ThemePalette = ThemePalette.CALM_PAPER)

/** Reads and changes light/dark mode and the color palette. */
@HiltViewModel
class AppearanceViewModel @Inject constructor(private val store: AppearanceStore) : ViewModel() {
    /** Current appearance choices. */
    val uiState: StateFlow<AppearanceUiState> =
        combine(store.themeMode, store.themePalette, ::AppearanceUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AppearanceUiState())

    fun setMode(mode: ThemeMode) {
        viewModelScope.launch { store.setThemeMode(mode) }
    }

    fun setPalette(palette: ThemePalette) {
        viewModelScope.launch { store.setThemePalette(palette) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
