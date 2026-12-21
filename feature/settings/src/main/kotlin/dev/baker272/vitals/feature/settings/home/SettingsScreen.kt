package dev.baker272.vitals.feature.settings.home

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.designsystem.component.GroupCard
import dev.baker272.vitals.core.designsystem.layout.glassBarPadding
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.settings.R
import dev.baker272.vitals.feature.settings.appearance.AppearanceSection
import dev.baker272.vitals.feature.settings.samsung.SamsungHealthSection

/**
 * The Settings tab. [onDataDeleted] runs after "Delete all app data" finishes, so the app can restart at the welcome screen.
 */
@Composable
fun SettingsScreen(
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onDataDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lockAvailable =
        remember(context) {
            BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
        }
    SettingsContent(
        state = state,
        lockAvailable = lockAvailable,
        onUnitSystem = viewModel::setUnitSystem,
        onAppLock = viewModel::setAppLockEnabled,
        onOpenPrivacy = onOpenPrivacy,
        onOpenDiagnostics = onOpenDiagnostics,
        onConfirmDelete = { viewModel.deleteAllData(onDataDeleted) },
        onMaxHeartRate = viewModel::setMaxHeartRate,
        modifier = modifier,
        appearance = { AppearanceSection() },
        samsung = { SamsungHealthSection() }
    )
}

/** Stateless content, shared with previews and screenshot tests. */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    lockAvailable: Boolean,
    onUnitSystem: (UnitSystem) -> Unit,
    onAppLock: (Boolean) -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onConfirmDelete: () -> Unit,
    onMaxHeartRate: (Int?) -> Unit = {},
    modifier: Modifier = Modifier,
    appearance: @Composable () -> Unit = {},
    samsung: @Composable () -> Unit = {}
) {
    val spacing = VitalsTheme.spacing
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .glassBarPadding()
            .padding(horizontal = spacing.xl, vertical = spacing.lg)
            .widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.heading())

        SectionHeading(R.string.settings_units_heading)
        GroupCard {
            UnitRow(UnitSystem.US, state.unitSystem, R.string.settings_units_us, R.string.settings_units_us_body, onUnitSystem)
            UnitRow(UnitSystem.METRIC, state.unitSystem, R.string.settings_units_metric, R.string.settings_units_metric_body, onUnitSystem)
        }

        SectionHeading(R.string.settings_maxhr_heading)
        GroupCard { MaxHeartRateRow(state.maxHeartRate, state.suggestedMaxHeartRate, onMaxHeartRate) }

        appearance()

        samsung()

        SectionHeading(R.string.settings_lock_heading)
        GroupCard { LockRow(checked = state.appLockEnabled, enabled = lockAvailable, onChange = onAppLock) }

        SectionHeading(R.string.settings_about_heading)
        GroupCard {
            LinkRow(R.string.settings_privacy, R.string.settings_privacy_body, onOpenPrivacy)
            LinkRow(R.string.settings_diagnostics, R.string.settings_diagnostics_body, onOpenDiagnostics)
        }

        SectionHeading(R.string.settings_delete_heading)
        Text(
            stringResource(if (state.samsungShown) R.string.settings_delete_body_samsung else R.string.settings_delete_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.heightIn(min = spacing.minTouchTarget)) {
            Text(stringResource(R.string.settings_delete_button))
        }
    }
    if (confirmDelete) {
        DeleteDialog(
            withSamsung = state.samsungShown,
            onConfirm = {
                confirmDelete = false
                onConfirmDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun DeleteDialog(withSamsung: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_delete_confirm_title)) },
        text = {
            Text(stringResource(if (withSamsung) R.string.settings_delete_confirm_body_samsung else R.string.settings_delete_confirm_body))
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_delete_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_delete_cancel)) } }
    )
}

private fun Modifier.heading(): Modifier = semantics { heading() }

@Composable
private fun SectionHeading(titleRes: Int) {
    Text(
        stringResource(titleRes),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = VitalsTheme.spacing.md).heading()
    )
}

@Composable
private fun UnitRow(unit: UnitSystem, selected: UnitSystem, titleRes: Int, bodyRes: Int, onSelect: (UnitSystem) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = VitalsTheme.spacing.minTouchTarget)
            .selectable(selected = unit == selected, role = Role.RadioButton, onClick = { onSelect(unit) }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = unit == selected, onClick = null)
        Column(Modifier.padding(start = VitalsTheme.spacing.md)) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(bodyRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LockRow(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = VitalsTheme.spacing.minTouchTarget)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_lock_title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(if (enabled) R.string.settings_lock_body else R.string.settings_lock_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(start = VitalsTheme.spacing.md))
    }
}

@Composable
private fun LinkRow(titleRes: Int, bodyRes: Int, onClick: () -> Unit) {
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
@Preview(name = "Main display", widthDp = 840, heightDp = 760)
@Composable
private fun SettingsPreview() {
    VitalsTheme {
        SettingsContent(SettingsUiState(), lockAvailable = true, {}, {}, {}, {}, {})
    }
}
