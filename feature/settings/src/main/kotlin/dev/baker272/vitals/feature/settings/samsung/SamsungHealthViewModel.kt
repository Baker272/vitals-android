package dev.baker272.vitals.feature.settings.samsung

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.data.repository.HealthRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the Samsung Health block shows. Null status means the check has not finished. */
data class SamsungHealthUiState(val status: SamsungHealthStatus? = null, val requesting: Boolean = false)

/**
 * Drives the Samsung Health block of Settings. The block exists only when [visible] is true, which is when this build
 * carries Samsung-only metrics. Nothing here asks for access except [connect], which follows an explicit tap.
 */
@HiltViewModel
class SamsungHealthViewModel @Inject constructor(private val gateway: SamsungHealthGateway, private val repository: HealthRepository) :
    ViewModel() {
    /** False in every build without Tier 2, so the block never appears there. */
    val visible: Boolean = repository.extraMetrics.isNotEmpty()

    private val _uiState = MutableStateFlow(SamsungHealthUiState())

    /** Current state of the block. */
    val uiState: StateFlow<SamsungHealthUiState> = _uiState.asStateFlow()

    /** Reads the status without showing anything. Call when Settings opens or resumes. */
    fun refresh() {
        if (!visible) return
        viewModelScope.launch { _uiState.value = _uiState.value.copy(status = gateway.status()) }
    }

    /** Shows Samsung Health's consent screen, then syncs so the new rows arrive. */
    fun connect(activity: Activity) {
        if (!visible || _uiState.value.requesting) return
        _uiState.value = _uiState.value.copy(requesting = true)
        viewModelScope.launch {
            val status = gateway.requestAccess(activity)
            _uiState.value = SamsungHealthUiState(status = status, requesting = false)
            if (status == SamsungHealthStatus.CONNECTED) repository.requestSync()
        }
    }
}
