package dev.baker272.vitals.feature.workouts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.baker272.vitals.core.designsystem.component.EmptyState
import dev.baker272.vitals.core.designsystem.component.HeroPanel
import dev.baker272.vitals.core.designsystem.component.InfoBubble
import dev.baker272.vitals.core.designsystem.component.InfoContent
import dev.baker272.vitals.core.designsystem.component.LastUpdatedStamp
import dev.baker272.vitals.core.designsystem.component.LoadingPlaceholder
import dev.baker272.vitals.core.designsystem.component.StatRow
import dev.baker272.vitals.core.designsystem.layout.PushedScreenScaffold
import dev.baker272.vitals.core.designsystem.layout.VitalsListDetail
import dev.baker272.vitals.core.designsystem.layout.glassBarHeight
import dev.baker272.vitals.core.designsystem.layout.glassBarPadding
import dev.baker272.vitals.core.designsystem.layout.glassTopPadding
import dev.baker272.vitals.core.designsystem.layout.isExpandedWidth
import dev.baker272.vitals.core.designsystem.motion.CountUpText
import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/**
 * The Workouts tab. Unfolded it is a list with the chosen workout beside it; on the cover display it is the list, and a tap
 * opens the detail. The open workout is saved state, so fold, unfold and rotation keep it.
 */
@Composable
fun WorkoutsScreen(modifier: Modifier = Modifier, viewModel: WorkoutsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WorkoutsContent(state, viewModel::open, viewModel::close, modifier)
}

@Composable
internal fun WorkoutsContent(state: WorkoutsUiState, onOpen: (String) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        WorkoutsUiState.Loading -> LoadingPlaceholder(modifier.padding(VitalsTheme.spacing.lg), height = 220.dp)

        WorkoutsUiState.NotPermitted ->
            EmptyState(stringResource(R.string.not_permitted_title), stringResource(R.string.not_permitted_body), modifier)

        WorkoutsUiState.Empty -> EmptyState(stringResource(R.string.empty_title), stringResource(R.string.empty_body), modifier)

        is WorkoutsUiState.Ready -> {
            BackHandler(enabled = state.detailOpen && !isExpandedWidth(), onBack = onClose)
            VitalsListDetail(
                showDetail = state.detailOpen,
                list = { WorkoutList(state, onOpen) },
                detail = { WorkoutDetailPane(state.selected, state.updatedText, showBack = !isExpandedWidth(), onBack = onClose) },
                modifier = modifier
            )
        }
    }
}

@Composable
private fun WorkoutList(state: WorkoutsUiState.Ready, onOpen: (String) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = VitalsTheme.spacing.lg,
            top = VitalsTheme.spacing.lg,
            end = VitalsTheme.spacing.lg,
            bottom = VitalsTheme.spacing.lg + glassBarHeight()
        )
    ) {
        item(key = "title") {
            Text(
                stringResource(R.string.workouts_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(bottom = VitalsTheme.spacing.sm).semantics { heading() }
            )
        }
        state.days.forEach { day ->
            item(key = "day-${day.dateText}") {
                val label = day.label.labelRes()?.let { stringResource(it) } ?: day.dateText
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = VitalsTheme.spacing.md).semantics { heading() }
                )
            }
            items(day.workouts, key = { it.id }) { row -> WorkoutRowView(row, row.id == state.selected.id && isExpandedWidth(), onOpen) }
        }
    }
}

@Composable
private fun WorkoutRowView(row: WorkoutRow, selected: Boolean, onOpen: (String) -> Unit) {
    val name = row.title ?: stringResource(row.category.labelRes())
    val spoken = stringResource(R.string.row_summary, name, row.duration, row.distance.orEmpty(), row.startedAt).replace(", , ", ", ")
    val highlight = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background
    Row(
        Modifier
            .fillMaxWidth()
            .background(highlight, MaterialTheme.shapes.medium)
            .heightIn(min = VitalsTheme.spacing.minTouchTarget)
            .clickable(role = Role.Button) { onOpen(row.id) }
            .padding(horizontal = VitalsTheme.spacing.md, vertical = VitalsTheme.spacing.sm)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            Text(row.startedAt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(row.duration, style = MaterialTheme.typography.titleSmall)
            row.distance?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun WorkoutDetailPane(detail: WorkoutDetail, updatedText: String, showBack: Boolean, onBack: () -> Unit) {
    if (showBack) {
        PushedScreenScaffold(onBack = onBack, title = detail.title ?: stringResource(detail.category.labelRes())) {
            WorkoutDetailBody(detail, updatedText, topInset = true)
        }
    } else {
        WorkoutDetailBody(detail, updatedText, topInset = false)
    }
}

@Composable
private fun WorkoutDetailBody(detail: WorkoutDetail, updatedText: String, topInset: Boolean) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(if (topInset) Modifier.glassTopPadding() else Modifier)
            .glassBarPadding().padding(VitalsTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                detail.title ?: stringResource(detail.category.labelRes()),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            InfoBubble(info(detail))
        }
        Text(
            stringResource(R.string.detail_when, detail.dayText, detail.timeRange),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HeroPanel(hue = MetricHue.WORKOUTS) { CountUpText(detail.duration, style = MaterialTheme.typography.displayLarge) }
        detail.stats.forEach { StatRow(stringResource(it.kind.labelRes()), it.text) }
        if (updatedText.isNotEmpty()) LastUpdatedStamp(updatedText, originText = detail.source)
    }
}

@Composable
private fun info(detail: WorkoutDetail) = InfoContent(
    title = detail.title ?: stringResource(detail.category.labelRes()),
    what = stringResource(R.string.info_what),
    source = detail.source,
    how = stringResource(R.string.info_how)
)
