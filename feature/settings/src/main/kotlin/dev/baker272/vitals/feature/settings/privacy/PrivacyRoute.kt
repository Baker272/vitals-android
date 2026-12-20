package dev.baker272.vitals.feature.settings.privacy

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

/**
 * The privacy screen with its Samsung Health lines decided by the build: they appear only when the build carries
 * Samsung-only metrics, so a build that cannot read that data never lists it.
 */
@Composable
fun PrivacyRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: PrivacyViewModel = hiltViewModel()) {
    PrivacyScreen(
        onBack = onBack,
        modifier = modifier,
        samsungTypes = if (viewModel.samsungShown) SAMSUNG_PRIVACY_DATA_TYPES else emptyList(),
        showSamsungHistory = viewModel.historyShown
    )
}
