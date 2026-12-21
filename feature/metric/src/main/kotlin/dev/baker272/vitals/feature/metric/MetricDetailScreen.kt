package dev.baker272.vitals.feature.metric

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.baker272.vitals.core.charts.DonutChart
import dev.baker272.vitals.core.charts.MetricChart
import dev.baker272.vitals.core.charts.UsualRing
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.designsystem.component.EmptyState
import dev.baker272.vitals.core.designsystem.component.HeroPanel
import dev.baker272.vitals.core.designsystem.component.InfoBubble
import dev.baker272.vitals.core.designsystem.component.LastUpdatedStamp
import dev.baker272.vitals.core.designsystem.component.LoadingPlaceholder
import dev.baker272.vitals.core.designsystem.component.PeriodHeader
import dev.baker272.vitals.core.designsystem.component.RefreshBox
import dev.baker272.vitals.core.designsystem.component.StatRow
import dev.baker272.vitals.core.designsystem.component.StatusPill
import dev.baker272.vitals.core.designsystem.component.periodSwipe
import dev.baker272.vitals.core.designsystem.layout.PushedScreenScaffold
import dev.baker272.vitals.core.designsystem.layout.VitalsTabletopLayout
import dev.baker272.vitals.core.designsystem.layout.glassTopPadding
import dev.baker272.vitals.core.designsystem.motion.CountUpText
import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.MetricCatalog

private val ContentMaxWidth = 640.dp

/**
 * Detail for one metric: a chart over day, week or month with a plain summary. Chart on top and controls below when the
 * phone is half-folded on a table; one scrolling column otherwise.
 */
@Composable
fun MetricDetailScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: MetricDetailViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()
    val paging = PagingActions(period, viewModel::previousPeriod, viewModel::nextPeriod)
    MetricDetailContent(state, range, viewModel::selectRange, onBack, modifier, units, refreshing, viewModel::refresh, paging)
}

@Composable
internal fun MetricDetailContent(
    state: MetricUiState,
    range: MetricRange,
    onRange: (MetricRange) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    units: UnitSystem = UnitSystem.US,
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    paging: PagingActions? = null
) {
    val title = (state as? MetricUiState.Ready)?.content?.title
    PushedScreenScaffold(onBack = onBack, modifier = modifier, title = title) {
        RefreshBox(refreshing, onRefresh) { MetricBody(state, range, onRange, units, paging) }
    }
}

@Composable
private fun MetricBody(
    state: MetricUiState,
    range: MetricRange,
    onRange: (MetricRange) -> Unit,
    units: UnitSystem,
    paging: PagingActions?
) {
    val swipe = if (paging == null) Modifier else Modifier.periodSwipe(paging.period.canGoNext, paging.onPrevious, paging.onNext)
    Box(Modifier.fillMaxSize().then(swipe), contentAlignment = Alignment.TopCenter) {
        val inset = if (state is MetricUiState.Ready) Modifier else Modifier.glassTopPadding()
        Column(Modifier.widthIn(max = ContentMaxWidth).then(inset).padding(horizontal = VitalsTheme.spacing.lg)) {
            when (state) {
                MetricUiState.Loading -> LoadingPlaceholder(height = 220.dp)

                MetricUiState.UnknownMetric ->
                    EmptyState(stringResource(R.string.unknown_title), stringResource(R.string.unknown_body))

                is MetricUiState.PermissionMissing ->
                    EmptyState(state.title, stringResource(R.string.permission_body, state.title.lowercase()))

                is MetricUiState.NoData -> {
                    Title(state.title)
                    paging?.let { PeriodHeader(it.period.label, it.period.canGoNext, it.onPrevious, it.onNext) }
                    RangeTabs(range, onRange)
                    EmptyState(stringResource(R.string.no_data_title), stringResource(R.string.no_data_body, state.title.lowercase()))
                }

                is MetricUiState.Ready -> ReadyContent(state.content, range, onRange, units, paging)
            }
        }
    }
}

@Composable
private fun ReadyContent(
    content: MetricContent,
    range: MetricRange,
    onRange: (MetricRange) -> Unit,
    units: UnitSystem,
    paging: PagingActions?
) {
    val text = ValueText(units)
    val descriptor = MetricCatalog[content.metric]
    VitalsTabletopLayout(
        top = {
            Column(verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Title(content.title) }
                    InfoBubble(infoContent(content))
                }
                paging?.let { PeriodHeader(it.period.label, it.period.canGoNext, it.onPrevious, it.onNext) }
                HeadlineBlock(content.headline, content.metric.hue())
                // The Day circle and the Week or Month chart differ in height, so the slot eases between them instead of snapping.
                Column(Modifier.animateContentSize()) {
                    content.dayChart?.let { DayChartView(it) }
                    content.chart?.let {
                        val formatValue = remember(text, content.unit) { { value: Double -> text.format(content.unit, value).text } }
                        MetricChart(descriptor, it, formatValue, hue = content.metric.hue())
                    }
                }
            }
        },
        bottom = {
            Column(
                Modifier.padding(PaddingValues(top = VitalsTheme.spacing.md, bottom = VitalsTheme.spacing.xl)),
                verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)
            ) {
                RangeTabs(range, onRange)
                content.status?.let { StatusPill(it.toPill()) }
                Text(summaryLine(content), style = MaterialTheme.typography.bodyLarge)
                content.stats.forEach { StatRow(stringResource(it.kind.labelRes()), it.text) }
                if (content.range == MetricRange.DAY) Readings(content)
                if (content.updatedText.isNotEmpty()) LastUpdatedStamp(content.updatedText, originText = content.source)
            }
        }
    )
}

@Composable
private fun DayChartView(chart: DayChart) {
    when (chart) {
        is DayChart.Ring -> UsualRing(chart.content)
        is DayChart.Donut -> DonutChart(chart.content)
    }
}

@Composable
private fun Title(title: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
}

@Composable
private fun RangeTabs(selected: MetricRange, onSelect: (MetricRange) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        MetricRange.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, MetricRange.entries.size),
                modifier = Modifier.heightIn(min = VitalsTheme.spacing.minTouchTarget)
            ) { Text(stringResource(option.labelRes())) }
        }
    }
}

@Composable
private fun HeadlineBlock(headline: Headline, hue: MetricHue) {
    HeroPanel(hue = hue) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.xs)) {
            CountUpText(headline.value.number, style = MaterialTheme.typography.displayLarge)
            if (headline.value.unit.isNotEmpty()) {
                Text(
                    headline.value.unit,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = VitalsTheme.spacing.sm)
                )
            }
        }
        Text(headlineCaption(headline), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Readings(content: MetricContent) {
    Text(stringResource(R.string.readings_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    if (content.readings.isEmpty()) {
        Text(
            stringResource(R.string.readings_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    content.readings.forEach { StatRow(it.time, it.value) }
}

/** What paging needs on screen: the period label and the two moves. Null where a screen has no paging, such as previews. */
internal class PagingActions(val period: PeriodUi, val onPrevious: () -> Unit, val onNext: () -> Unit)
