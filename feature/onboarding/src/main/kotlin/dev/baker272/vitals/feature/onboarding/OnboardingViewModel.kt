package dev.baker272.vitals.feature.onboarding

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.datastore.OnboardingStore
import dev.baker272.vitals.data.repository.HealthRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Gates the app on Health Connect being usable and on the first-run welcome.
 *
 * Health Connect status is checked on every launch and resume. Permissions are requested only when the owner taps
 * Continue, never automatically, and any result counts as finished: a partial or empty grant still goes to Today, which
 * explains each metric that is not shared.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val gateway: HealthConnectGateway,
    private val store: OnboardingStore,
    private val repository: HealthRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow<OnboardingUiState>(OnboardingUiState.Checking)

    // Set before the save finishes, so a resume check that runs in between cannot bring the welcome screen back.
    private var finished = false

    /** Current gate state. */
    val uiState: StateFlow<OnboardingUiState> = mutableState.asStateFlow()

    /** Permissions to request on Continue. */
    val readPermissions: Set<String> get() = gateway.readPermissions

    /** Contract for the Health Connect permission screen. */
    val permissionContract: ActivityResultContract<Set<String>, Set<String>> get() = gateway.permissionContract

    init {
        refresh()
    }

    /** Re-checks Health Connect. Call on every resume so coming back from an update moves on. */
    fun refresh() {
        viewModelScope.launch {
            mutableState.value =
                when (gateway.status()) {
                    HealthConnectStatus.UNAVAILABLE -> OnboardingUiState.Unavailable

                    HealthConnectStatus.UPDATE_REQUIRED -> OnboardingUiState.UpdateRequired

                    HealthConnectStatus.AVAILABLE ->
                        if (finished || store.onboardingDone.first()) OnboardingUiState.Done else OnboardingUiState.Welcome
                }
        }
    }

    /** The owner closed the Health Connect permission screen. Whatever they granted, onboarding is finished. */
    fun onPermissionResult() {
        finished = true
        viewModelScope.launch {
            store.markOnboardingDone()
            repository.requestSync()
            mutableState.value = OnboardingUiState.Done
        }
    }

    /** Where to send the owner to update Health Connect, most preferred first. */
    fun updateIntents(): List<Intent> = gateway.updateIntents()
}
