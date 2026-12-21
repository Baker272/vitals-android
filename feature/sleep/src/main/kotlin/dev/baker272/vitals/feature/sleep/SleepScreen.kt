package dev.baker272.vitals.feature.sleep

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import dev.baker272.vitals.core.charts.MetricChart
import dev.baker272.vitals.core.charts.SleepStageTimeline
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.designsystem.component.EmptyState
import dev.baker272.vitals.core.designsystem.component.HeroPanel
import dev.baker272.vitals.core.designsystem.component.InfoBubble
import dev.baker272.vitals.core.designsystem.component.InfoContent
import dev.baker272.vitals.core.designsystem.component.LastUpdatedStamp
import dev.baker272.vitals.core.designsystem.component.LoadingPlaceholder
import dev.baker272.vitals.core.designsystem.component.RefreshBox
import dev.baker272.vitals.core.designsystem.component.SectionHeader
import dev.baker272.vitals.core.designsystem.component.StatRow
import dev.baker272.vitals.core.designsystem.component.StatusPill
import dev.baker272.vitals.core.designsystem.layout.VitalsTabletopLayout
import dev.baker272.vitals.core.designsystem.motion.CountUpText
import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId

private val ContentMaxWidth = 640.dp

/** The Sleep tab: last night's stage timeline and totals, a trend over recent nights, and a picker for earlier nights. */
@Composable
fun SleepScreen(modifier: Modifier = Modifier, viewModel: SleepViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    RefreshBox(refreshing, viewModel::refresh, modifier) {
        SleepContentView(state, viewModel::selectNight, viewModel::selectRange, Modifier)
    }
}

@Composable
internal fun SleepContentView(
    state: SleepUiState,
    onNight: (String) -> Unit,
    onRange: (SleepRange) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = ContentMaxWidth).padding(horizontal = VitalsTheme.spacing.lg)) {
            when (state) {
                SleepUiState.Loading -> LoadingPlaceholder(height = 220.dp)

                SleepUiState.PermissionMissing -> EmptyState(
                    stringResource(R.string.permission_title),
                    stringResource(R.string.permission_body)
                )

                SleepUiState.NoData -> EmptyState(stringResource(R.string.no_data_title), stringResource(R.string.no_data_body))

                is SleepUiState.Ready -> ReadyContent(state.content, onNight, onRange)
            }
        }
    }
}

@Composable
private fun ReadyContent(content: SleepContent, onNight: (String) -> Unit, onRange: (SleepRange) -> Unit) {
    val night = content.night
    VitalsTabletopLayout(
        top = {
            Column(verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.sleep_title),
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                    InfoBubble(info(content))
                }
                HeroPanel(hue = MetricHue.SLEEP) {
                    CountUpText(night.asleepText, style = MaterialTheme.typography.displayLarge)
                    Text(
                        if (night.isLastNight) {
                            stringResource(R.string.headline_last_night)
                        } else {
                            stringResource(R.string.headline_night_ending, night.wokeText)
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                SleepStageTimeline(night.timeline)
            }
        },
        bottom = {
            Column(
                Modifier.padding(top = VitalsTheme.spacing.md, bottom = VitalsTheme.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)
            ) {
                StatRow(stringResource(R.string.in_bed), night.inBedText)
                night.stages.forEach { StatRow(stringResource(it.lane.labelRes()), it.text) }
                Trend(content, onRange)
                Nights(content, onNight)
                if (content.updatedText.isNotEmpty()) LastUpdatedStamp(content.updatedText, originText = night.source)
            }
        }
    )
}

@Composable
private fun Trend(content: SleepContent, onRange: (SleepRange) -> Unit) {
    val descriptor = MetricCatalog[MetricId.SLEEP_DURATION]
    val text = ValueText(UnitSystem.US)
    SectionHeader(stringResource(R.string.trend_title))
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        SleepRange.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == content.range,
                onClick = { onRange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, SleepRange.entries.size),
                modifier = Modifier.heightIn(min = VitalsTheme.spacing.minTouchTarget)
            ) { Text(stringResource(option.labelRes())) }
        }
    }
    content.status?.let { StatusPill(it.toPill()) }
    content.usual?.let { Text(stringResource(R.string.usual_line, it.text), style = MaterialTheme.typography.bodyLarge) }
    MetricChart(descriptor, content.trend, { value -> text.format(descriptor.unit, value).text }, hue = MetricHue.SLEEP)
}

@Composable
private fun Nights(content: SleepContent, onNight: (String) -> Unit) {
    SectionHeader(stringResource(R.string.nights_title))
    content.nights.forEach { choice ->
        val selected = choice.id == content.night.id
        val label = stringResource(R.string.night_choice, choice.wokeText, choice.asleepText)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = VitalsTheme.spacing.minTouchTarget)
                .clickable(role = Role.Button) { onNight(choice.id) }
                .semantics { contentDescription = label },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                choice.wokeText,
                style = if (selected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Text(choice.asleepText, style = if (selected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun info(content: SleepContent) = InfoContent(
    title = stringResource(R.string.sleep_title),
    what = stringResource(R.string.info_what),
    source = content.night.source.ifEmpty { stringResource(R.string.info_source_none) },
    how = content.usual?.let { stringResource(R.string.info_how, it.windowDays) } ?: stringResource(R.string.info_how_learning)
)
