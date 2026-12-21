package dev.baker272.vitals.feature.settings.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.baker272.vitals.core.designsystem.component.InfoBubble
import dev.baker272.vitals.core.designsystem.component.InfoContent
import dev.baker272.vitals.core.designsystem.component.LoadingPlaceholder
import dev.baker272.vitals.core.designsystem.layout.PushedScreenScaffold
import dev.baker272.vitals.core.designsystem.layout.glassBarHeight
import dev.baker272.vitals.core.designsystem.layout.glassTopInset
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.settings.R

/** Hilt-wired data check. Read only: there is deliberately no copy, share or export action (W8 condition D1). */
@Composable
fun DiagnosticsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: DiagnosticsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DiagnosticsContent(state = state, onBack = onBack, modifier = modifier)
}

/** Stateless content, shared with previews and screenshot tests. */
@Composable
fun DiagnosticsContent(state: DiagnosticsUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = VitalsTheme.spacing
    PushedScreenScaffold(onBack = onBack, modifier = modifier, title = stringResource(R.string.diagnostics_title)) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = spacing.xl,
                top = spacing.lg + glassTopInset(),
                end = spacing.xl,
                bottom = spacing.lg + glassBarHeight()
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.lg)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        stringResource(R.string.diagnostics_title),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(stringResource(R.string.diagnostics_intro), style = MaterialTheme.typography.bodyMedium)
                    if (state is DiagnosticsUiState.Loaded) {
                        Text(
                            state.updatedText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            when (state) {
                DiagnosticsUiState.Loading -> item { LoadingPlaceholder() }

                is DiagnosticsUiState.Loaded -> {
                    items(state.rows, key = { it.key }) { row -> DiagnosticsRow(row) }
                    state.speedProfile?.let { speed ->
                        item {
                            Text(
                                stringResource(R.string.diagnostics_speed_line, stringResource(speed.labelRes)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    item {
                        Text(
                            stringResource(R.string.diagnostics_footer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsRow(row: DiagnosticsRowUi, modifier: Modifier = Modifier) {
    val spacing = VitalsTheme.spacing
    val title = stringResource(row.titleRes)
    val info = InfoContent(
        title = title,
        what = stringResource(R.string.diagnostics_info_what),
        source = stringResource(R.string.diagnostics_info_source),
        how = stringResource(R.string.diagnostics_info_how)
    )
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                InfoBubble(info)
            }
            Text(stringResource(row.status.labelRes), style = MaterialTheme.typography.bodyMedium)
            Text(
                pluralStringResource(R.plurals.diagnostics_days, row.daysWithData, row.daysWithData),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                row.newest?.let { stringResource(R.string.diagnostics_newest, it.dayText, it.timeText) }
                    ?: stringResource(R.string.diagnostics_newest_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                row.writers?.let { stringResource(R.string.diagnostics_writers, it) } ?: stringResource(R.string.diagnostics_writers_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            row.exerciseTypes?.let {
                Text(
                    stringResource(R.string.diagnostics_exercise_types, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(name = "Cover display", widthDp = 360, heightDp = 780)
@Preview(name = "Main display", widthDp = 840, heightDp = 760)
@Composable
private fun DiagnosticsPreview() {
    VitalsTheme {
        DiagnosticsContent(
            state = DiagnosticsUiState.Loaded(
                rows = listOf(
                    DiagnosticsRowUi(
                        "steps",
                        R.string.diagnostics_row_steps,
                        DiagnosticsStatus.FOUND,
                        12,
                        NewestRecordText("Tue 8 Dec", "7:42 am"),
                        "Samsung Health"
                    ),
                    DiagnosticsRowUi("weight", R.string.diagnostics_row_weight, DiagnosticsStatus.NOT_PERMITTED, 0, null, null)
                ),
                updatedText = "Updated 5 min ago"
            ),
            onBack = {}
        )
    }
}
