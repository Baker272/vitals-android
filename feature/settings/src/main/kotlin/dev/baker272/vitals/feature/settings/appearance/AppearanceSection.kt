package dev.baker272.vitals.feature.settings.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.baker272.vitals.core.common.ThemeMode
import dev.baker272.vitals.core.common.ThemePalette
import dev.baker272.vitals.core.designsystem.component.GroupCard
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.settings.R

/** The Appearance block of Settings: light or dark, and the color palette. Reads and writes through [AppearanceViewModel]. */
@Composable
fun AppearanceSection(modifier: Modifier = Modifier, viewModel: AppearanceViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AppearanceContent(state, viewModel::setMode, viewModel::setPalette, modifier)
}

/** Stateless content, shared with previews and screenshot tests. */
@Composable
fun AppearanceContent(
    state: AppearanceUiState,
    onMode: (ThemeMode) -> Unit,
    onPalette: (ThemePalette) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)) {
        Heading(R.string.settings_appearance_heading)
        GroupCard {
            ChoiceRow(ThemeMode.SYSTEM, state.mode, R.string.settings_mode_system, R.string.settings_mode_system_body, onMode)
            ChoiceRow(ThemeMode.LIGHT, state.mode, R.string.settings_mode_light, null, onMode)
            ChoiceRow(ThemeMode.DARK, state.mode, R.string.settings_mode_dark, null, onMode)
        }
        Heading(R.string.settings_palette_heading)
        GroupCard {
            PALETTES.forEach { option ->
                ChoiceRow(option.palette, state.palette, option.title, option.body, onPalette, option.swatch)
            }
        }
    }
}

private class PaletteOption(val palette: ThemePalette, val title: Int, val body: Int, val swatch: Color)

private val PALETTES =
    listOf(
        PaletteOption(ThemePalette.CALM_PAPER, R.string.settings_palette_calm, R.string.settings_palette_calm_body, Color(0xFF4F7A63)),
        PaletteOption(ThemePalette.DUSK, R.string.settings_palette_dusk, R.string.settings_palette_dusk_body, Color(0xFF4658B8)),
        PaletteOption(ThemePalette.SUNRISE, R.string.settings_palette_sunrise, R.string.settings_palette_sunrise_body, Color(0xFF0B7078)),
        PaletteOption(ThemePalette.MATERIAL_YOU, R.string.settings_palette_you, R.string.settings_palette_you_body, Color(0xFF8C5000))
    )

@Composable
private fun Heading(titleRes: Int) {
    Text(
        stringResource(titleRes),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = VitalsTheme.spacing.md).semantics { heading() }
    )
}

@Composable
private fun <T> ChoiceRow(value: T, selected: T, titleRes: Int, bodyRes: Int?, onSelect: (T) -> Unit, swatch: Color? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = VitalsTheme.spacing.minTouchTarget)
            .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = value == selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = VitalsTheme.spacing.md)) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.bodyLarge)
            if (bodyRes != null) {
                Text(
                    stringResource(bodyRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (swatch != null) Spacer(Modifier.size(20.dp).background(swatch, CircleShape))
    }
}
