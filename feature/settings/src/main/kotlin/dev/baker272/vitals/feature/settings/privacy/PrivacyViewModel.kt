package dev.baker272.vitals.feature.settings.privacy

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.data.repository.HealthRepository
import javax.inject.Inject

/** Decides whether the privacy screen lists Samsung Health data. */
@HiltViewModel
class PrivacyViewModel @Inject constructor(repository: HealthRepository) : ViewModel() {
    /** True only in a build that carries Samsung-only metrics (Tier 2). */
    val samsungShown: Boolean = repository.extraMetrics.isNotEmpty()
}
