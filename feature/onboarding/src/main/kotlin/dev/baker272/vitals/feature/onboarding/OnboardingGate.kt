package dev.baker272.vitals.feature.onboarding

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Shows [content] once onboarding is done and Health Connect is usable, and the matching onboarding screen otherwise.
 * Health Connect is re-checked on every resume, so returning from an update continues on its own.
 */
@Composable
fun OnboardingGate(
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
    content: @Composable () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(viewModel.permissionContract) { viewModel.onPermissionResult() }
    if (state == OnboardingUiState.Done) {
        content()
    } else {
        OnboardingScreen(
            state = state,
            onContinue = { launcher.launch(viewModel.readPermissions) },
            onOpenPrivacy = onOpenPrivacy,
            onUpdate = { openFirstHandled(context, viewModel.updateIntents()) },
            onCheckAgain = viewModel::refresh,
            modifier = modifier
        )
    }
}

/** Starts the first intent that an app can handle. If none can be handled the screen stays so the owner can try again. */
private fun openFirstHandled(context: Context, intents: List<Intent>) {
    for (intent in intents) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next way to open the update page.
        }
    }
}
