package dev.baker272.vitals.feature.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.baker272.vitals.core.charts.Sparkline
import dev.baker272.vitals.core.common.DisplayValue
import dev.baker272.vitals.core.designsystem.component.StatusPill
import dev.baker272.vitals.core.designsystem.layout.glassBarHeight
import dev.baker272.vitals.core.designsystem.motion.CountUpText
import dev.baker272.vitals.core.designsystem.motion.popIn
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.designsystem.theme.cardBrush
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.WorkoutCategory

/**
 * The Today tab. Cards sit in one column on the cover display and flow into a grid when unfolded; the grid adapts to the
 * width it is given, so fold, unfold and rotation reflow without reloading. [onOpenMetric] may be null until metric detail
 * is wired, in which case metric cards are not tappable.
 */
@Composable
fun TodayScreen(
    onOpenMetric: ((MetricId) -> Unit)?,
    onOpenSleep: () -> Unit,
    onOpenWorkouts: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TodayContent(state, onOpenMetric, onOpenSleep, onOpenWorkouts, modifier)
}

@Composable
internal fun TodayContent(
    state: TodayUiState,
    onOpenMetric: ((MetricId) -> Unit)?,
    onOpenSleep: () -> Unit,
    onOpenWorkouts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = VitalsTheme.spacing
    LazyVerticalGrid(
        columns = GridCells.Adaptive(CARD_MIN_WIDTH),
        state = rememberLazyGridState(),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing.lg, top = spacing.lg, end = spacing.lg, bottom = spacing.lg + glassBarHeight()),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "header") { Header(state) }
        itemsIndexed(state.cards, key = { _, card -> card.id.name }) { index, card ->
            val open: (() -> Unit)? =
                when (val target = card.target) {
                    is OpenTarget.Metric -> onOpenMetric?.let { handler -> { handler(target.id) } }
                    OpenTarget.Sleep -> onOpenSleep
                    OpenTarget.Workouts -> onOpenWorkouts
                    null -> null
                }
            TodayCardView(card, open, hero = card.content is CardContent.Value, modifier = Modifier.popIn(index))
        }
    }
}

@Composable
private fun Header(state: TodayUiState) {
    Column(Modifier.fillMaxWidth().padding(bottom = VitalsTheme.spacing.sm)) {
        Text(stringResource(R.string.today_title), style = MaterialTheme.typography.headlineLarge)
        Text(state.dateText, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(state.updatedText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.syncFailed) {
            Text(
                stringResource(R.string.today_sync_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TodayCardView(card: TodayCard, onOpen: (() -> Unit)?, hero: Boolean, modifier: Modifier = Modifier) {
    var showInfo by rememberSaveable(card.id) { mutableStateOf(false) }
    val title = stringResource(card.id.titleRes())
    val summary = cardSummary(card, title)
    val openLabel = stringResource(R.string.open_card)
    // Value cards are filled with their metric hue, so muted text uses the on-fill color to keep AA contrast.
    val mutedColor = if (hero) VitalsTheme.colors.onHero else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = if (hero) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (hero) VitalsTheme.colors.onHero else MaterialTheme.colorScheme.onSurface,
        border = if (hero) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.let {
                if (hero) it.background(card.id.hue().cardBrush()) else it
            }.padding(VitalsTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (!hero) {
                    Box(Modifier.size(HUE_DOT).background(VitalsTheme.colors.hue(card.id.hue()), CircleShape))
                    Spacer(Modifier.width(VitalsTheme.spacing.sm))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = mutedColor,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                InfoButton(onClick = { showInfo = true }, tint = if (hero) VitalsTheme.colors.onHero else MaterialTheme.colorScheme.primary)
            }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .let { base -> if (onOpen != null) base.clickable(onClickLabel = openLabel, onClick = onOpen) else base }
                        .semantics(mergeDescendants = true) { contentDescription = summary },
                verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)
            ) {
                Box(Modifier.clearAndSetSemantics { }) { CardBody(card, hero, mutedColor) }
            }
        }
    }
    if (showInfo) InfoDialog(card, title, onDismiss = { showInfo = false })
}

@Composable
private fun CardBody(card: TodayCard, hero: Boolean, mutedColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)) {
        when (val content = card.content) {
            is CardContent.Value -> {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.xs)) {
                    CountUpText(
                        content.value.number,
                        style = MaterialTheme.typography.displayMedium
                    )
                    if (content.value.unit.isNotEmpty()) {
                        Text(
                            content.value.unit,
                            style = MaterialTheme.typography.titleMedium,
                            color = mutedColor,
                            modifier = Modifier.padding(bottom = VitalsTheme.spacing.xs)
                        )
                    }
                }
                content.detail?.let {
                    Text(
                        detailText(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor
                    )
                }
            }

            is CardContent.Workouts -> content.lines.forEach { line ->
                Text(workoutLineText(line), style = MaterialTheme.typography.bodyLarge)
            }

            CardContent.NoData -> Muted(stringResource(card.id.emptyRes()))

            CardContent.PermissionMissing -> Muted(stringResource(R.string.permission_missing))

            CardContent.Unavailable -> Muted(stringResource(R.string.unavailable))
        }
        if (card.drift != null || card.trend != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                card.drift?.let { StatusPill(it.kind.toStatus()) }
                Spacer(Modifier.weight(1f))
                card.trend?.let {
                    if (hero) {
                        Sparkline(
                            it,
                            lineColor = VitalsTheme.colors.onHero,
                            bandColor = VitalsTheme.colors.onHero.copy(alpha = HERO_BAND_ALPHA)
                        )
                    } else {
                        Sparkline(it, lineColor = VitalsTheme.colors.hue(card.id.hue()))
                    }
                }
            }
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val CARD_MIN_WIDTH = 300.dp
private val HUE_DOT = 12.dp
private const val HERO_BAND_ALPHA = 0.18f

private val PreviewState = TodayUiState(
    dateText = "Tue 8 Dec",
    updatedText = "Updated 5 min ago",
    syncFailed = false,
    cards = listOf(
        TodayCard(
            TodayCardId.STEPS,
            CardContent.Value(DisplayValue("8,412", "", "8,412"), CardDetail.SoFarToday),
            DriftInfo(DriftKind.STEADY, "6,800 to 11,200", 28)
        ),
        TodayCard(TodayCardId.SLEEP, CardContent.Value(DisplayValue("7 h 42 min", "", "7 hours 42 minutes"), CardDetail.WokeAt("6:52 am"))),
        TodayCard(TodayCardId.BLOOD_OXYGEN, CardContent.PermissionMissing),
        TodayCard(TodayCardId.WORKOUTS, CardContent.NoData)
    )
)

@Preview(name = "Cover display", widthDp = 360, heightDp = 780)
@Preview(name = "Main display", widthDp = 840, heightDp = 760)
@Preview(name = "Large font", widthDp = 360, heightDp = 780, fontScale = 2f)
@Composable
private fun TodayPreview() {
    VitalsTheme {
        Surface(color = MaterialTheme.colorScheme.background) { TodayContent(PreviewState, null, {}, {}) }
    }
}
