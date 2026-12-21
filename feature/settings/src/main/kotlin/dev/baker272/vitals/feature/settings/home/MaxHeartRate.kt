package dev.baker272.vitals.feature.settings.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.settings.R

/**
 * The max heart rate row and its edit dialog. A suggestion from the owner's own workouts only fills the box, and nothing is
 * saved until the owner taps Save. Max heart rate is never worked out from age.
 */
@Composable
internal fun MaxHeartRateRow(maxHeartRate: Int?, suggestion: Int?, onChange: (Int?) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = VitalsTheme.spacing.minTouchTarget)
            .clickable(role = Role.Button, onClick = { editing = true })
            .padding(vertical = VitalsTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_maxhr_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.settings_maxhr_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            maxHeartRate?.let { stringResource(R.string.settings_maxhr_value, it) } ?: stringResource(R.string.settings_maxhr_unset),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = VitalsTheme.spacing.md)
        )
    }
    if (editing) {
        MaxHeartRateDialog(
            current = maxHeartRate,
            suggestion = suggestion.takeIf { maxHeartRate == null },
            onSave = {
                onChange(it)
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
}

@Composable
private fun MaxHeartRateDialog(current: Int?, suggestion: Int?, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current?.toString().orEmpty()) }
    val range = SettingsViewModel.VALID_MAX_HEART_RATE
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in range
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_maxhr_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter(Char::isDigit).take(MAX_DIGITS) },
                    label = { Text(stringResource(R.string.settings_maxhr_field)) },
                    isError = text.isNotEmpty() && !valid,
                    supportingText = {
                        if (text.isNotEmpty() && !valid) {
                            Text(stringResource(R.string.settings_maxhr_error, range.first, range.last))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                if (suggestion != null) {
                    TextButton(
                        onClick = { text = suggestion.toString() },
                        modifier = Modifier.heightIn(min = VitalsTheme.spacing.minTouchTarget)
                    ) { Text(stringResource(R.string.settings_maxhr_suggest, suggestion)) }
                    Text(
                        stringResource(R.string.settings_maxhr_suggest_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(parsed) }, enabled = valid) { Text(stringResource(R.string.settings_maxhr_save)) }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.settings_maxhr_clear)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_maxhr_cancel)) }
            }
        }
    )
}

private const val MAX_DIGITS = 3
