package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.R
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

private val SwipeDistance = 72.dp
private const val ICON_SIZE = 24

/** Which way a finished horizontal drag of [totalDx] pixels pages: -1 for the previous period, 1 for the next, 0 for neither. */
fun pageDirection(totalDx: Float, thresholdPx: Float): Int = when {
    totalDx >= thresholdPx -> -1
    totalDx <= -thresholdPx -> 1
    else -> 0
}

/**
 * Swipe to page through periods. Dragging right goes to the previous period and left to the next one, like turning pages of
 * a book. Next is ignored when [canGoNext] is false, so nothing pages past today. Only drags nobody inside consumed reach
 * here: charts keep their own scrubbing, which starts with a long press. A light tick marks a page.
 */
@Composable
fun Modifier.periodSwipe(canGoNext: Boolean, onPrevious: () -> Unit, onNext: () -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { SwipeDistance.toPx() }
    val canNext by rememberUpdatedState(canGoNext)
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    return pointerInput(threshold) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragCancel = { total = 0f },
            onDragEnd = {
                val direction = pageDirection(total, threshold)
                total = 0f
                if (direction < 0) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    previous()
                } else if (direction > 0 && canNext) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    next()
                }
            },
            onHorizontalDrag = { _, delta -> total += delta }
        )
    }
}

/**
 * The period being shown, with arrows for the same paging the swipe does. The arrows are the way to page with TalkBack or
 * without a swipe. The label is announced when it changes.
 */
@Composable
fun PeriodHeader(label: String, canGoNext: Boolean, onPrevious: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(VitalsTheme.spacing.minTouchTarget)) {
            Icon(ChevronLeft, contentDescription = stringResource(R.string.ds_period_previous))
        }
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        IconButton(onClick = onNext, enabled = canGoNext, modifier = Modifier.size(VitalsTheme.spacing.minTouchTarget)) {
            Icon(ChevronRight, contentDescription = stringResource(R.string.ds_period_next))
        }
    }
}

private fun chevron(name: String, path: String): ImageVector =
    ImageVector.Builder(name, ICON_SIZE.dp, ICON_SIZE.dp, ICON_SIZE.toFloat(), ICON_SIZE.toFloat(), autoMirror = true)
        .addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ).build()

private val ChevronLeft: ImageVector = chevron("ChevronLeft", "M15,6L9,12L15,18")
private val ChevronRight: ImageVector = chevron("ChevronRight", "M9,6L15,12L9,18")
