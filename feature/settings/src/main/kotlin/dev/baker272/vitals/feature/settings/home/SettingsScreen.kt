package dev.baker272.vitals.feature.settings.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.settings.R

/** The Settings tab. Grows a row per settings area; today it links to Privacy and the data check. */
@Composable
fun SettingsScreen(onOpenPrivacy: () -> Unit, onOpenDiagnostics: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = VitalsTheme.spacing
    Column(
        modifier.fillMaxSize().padding(horizontal = spacing.xl, vertical = spacing.lg).widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() }
        )
        SettingsRow(R.string.settings_privacy, R.string.settings_privacy_body, onOpenPrivacy)
        SettingsRow(R.string.settings_diagnostics, R.string.settings_diagnostics_body, onOpenDiagnostics)
    }
}

@Composable
private fun SettingsRow(titleRes: Int, bodyRes: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = VitalsTheme.spacing.minTouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = VitalsTheme.spacing.md)
    ) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(bodyRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(name = "Cover display", widthDp = 360, heightDp = 780)
@Composable
private fun SettingsScreenPreview() {
    VitalsTheme { SettingsScreen(onOpenPrivacy = {}, onOpenDiagnostics = {}) }
}
