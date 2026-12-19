package dev.baker272.vitals.feature.settings.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.data.repository.HealthRepository
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Reads the data check from the cache only, so it works with Health Connect closed and never logs anything. */
@HiltViewModel
class DiagnosticsViewModel @Inject constructor(repository: HealthRepository, private val clock: Clock) : ViewModel() {
    /** Current state of the screen. */
    val uiState: StateFlow<DiagnosticsUiState> =
        combine(repository.observeDiagnostics(), repository.syncStatus) { records, sync ->
            DiagnosticsUiState.Loaded(
                rows = records.map { DiagnosticsMapper.toRow(it, clock.zone) },
                updatedText = TimeText.lastUpdated(sync.lastSuccess, clock.instant(), clock.zone)
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), DiagnosticsUiState.Loading)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
