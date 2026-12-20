package dev.baker272.vitals.feature.settings.samsung

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.baker272.vitals.core.designsystem.component.GroupCard
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.settings.R

/**
 * The Samsung Health block of Settings. Draws nothing unless this build carries Samsung-only metrics, and never asks for
 * access by itself: only the Connect button does.
 */
@Composable
fun SamsungHealthSection(modifier: Modifier = Modifier, viewModel: SamsungHealthViewModel = hiltViewModel()) {
    if (!viewModel.visible) return
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    SamsungHealthContent(state, onConnect = { context.findActivity()?.let(viewModel::connect) }, modifier = modifier)
}

/** Stateless content, shared with previews and screenshot tests. */
@Composable
fun SamsungHealthContent(state: SamsungHealthUiState, onConnect: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = VitalsTheme.spacing
    val status = state.status ?: return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Text(
            stringResource(R.string.settings_samsung_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.md).semantics { heading() }
        )
        GroupCard {
            Column(Modifier.fillMaxWidth().padding(vertical = spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(stringResource(status.bodyRes()), style = MaterialTheme.typography.bodyMedium)
                if (status == SamsungHealthStatus.NOT_CONNECTED) {
                    OutlinedButton(
                        onClick = onConnect,
                        enabled = !state.requesting,
                        modifier = Modifier.heightIn(min = spacing.minTouchTarget)
                    ) { Text(stringResource(R.string.settings_samsung_connect)) }
                }
            }
        }
    }
}

private fun SamsungHealthStatus.bodyRes(): Int = when (this) {
    SamsungHealthStatus.CONNECTED -> R.string.settings_samsung_connected
    SamsungHealthStatus.NOT_CONNECTED -> R.string.settings_samsung_not_connected
    SamsungHealthStatus.NOT_INSTALLED -> R.string.settings_samsung_not_installed
    SamsungHealthStatus.UPDATE_REQUIRED -> R.string.settings_samsung_update
    SamsungHealthStatus.UNAVAILABLE -> R.string.settings_samsung_unavailable
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
