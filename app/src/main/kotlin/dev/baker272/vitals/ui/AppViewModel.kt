package dev.baker272.vitals.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.data.repository.HealthRepository
import javax.inject.Inject
import kotlinx.coroutines.launch

/** App-level state. Nothing triggers sync on its own, so the shell asks for one on start and on every resume. */
@HiltViewModel
class AppViewModel @Inject constructor(private val repository: HealthRepository) : ViewModel() {
    /** Called each time the app comes to the foreground, including first start. */
    fun onForeground() {
        viewModelScope.launch { repository.requestSync() }
    }
}
