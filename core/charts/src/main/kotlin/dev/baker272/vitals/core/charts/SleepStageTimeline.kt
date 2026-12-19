package dev.baker272.vitals.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

private val LaneHeight: Dp = 36.dp
private val LabelWidth: Dp = 72.dp
private val BarCorner: Dp = 4.dp
private const val DEEP_ALPHA = 1f
private const val LIGHT_ALPHA = 0.55f
private const val REM_ALPHA = 0.8f
private const val AWAKE_ALPHA = 0.5f
private const val BAR_HEIGHT_SHARE = 0.6f

/**
 * One night of sleep as a stage timeline: a lane per stage, with bars where that stage lasted.
 *
 * Only lanes that have data are drawn. A session with no stage detail is a single "Asleep" lane. Colors come from the
 * theme: sleeping stages are tones of the accent, awake is a neutral outline tone. The lane label carries the meaning,
 * so color is never the only signal. The whole timeline is one TalkBack node carrying [SleepText.summary].
 */
@Composable
fun SleepStageTimeline(timeline: SleepTimeline, modifier: Modifier = Modifier, locale: Locale = Locale.getDefault()) {
    val summary = remember(timeline, locale) { SleepText.summary(timeline, locale) }
    val lanes = timeline.lanes.ifEmpty { listOf(SleepLane.ASLEEP) }
    val bars = if (timeline.bars.isEmpty()) listOf(SleepBar(SleepLane.ASLEEP, 0f, 1f)) else timeline.bars
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary }) {
        lanes.forEach { lane -> LaneRow(lane, bars.filter { it.lane == lane }) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(SleepText.clock(timeline.start, locale), style = MaterialTheme.typography.labelMedium)
            Text(SleepText.clock(timeline.end, locale), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun LaneRow(lane: SleepLane, bars: List<SleepBar>) {
    val color = laneColor(lane)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(Modifier.fillMaxWidth().heightIn(min = LaneHeight), verticalAlignment = Alignment.CenterVertically) {
        Text(
            lane.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(LabelWidth)
        )
        Canvas(Modifier.weight(1f).fillMaxHeight().heightIn(min = LaneHeight)) {
            val corner = CornerRadius(BarCorner.toPx())
            val barHeight = size.height * BAR_HEIGHT_SHARE
            val top = (size.height - barHeight) / 2f
            drawRoundRect(track, Offset(0f, top), Size(size.width, barHeight), corner)
            bars.forEach { bar ->
                val left = bar.startFraction * size.width
                val width = ((bar.endFraction - bar.startFraction) * size.width).coerceAtLeast(1f)
                drawRoundRect(color, Offset(left, top), Size(width, barHeight), corner)
            }
        }
    }
}

@Composable
private fun laneColor(lane: SleepLane): Color {
    val accent = MaterialTheme.colorScheme.primary
    return when (lane) {
        SleepLane.DEEP, SleepLane.ASLEEP -> accent.copy(alpha = DEEP_ALPHA)
        SleepLane.REM -> accent.copy(alpha = REM_ALPHA)
        SleepLane.LIGHT -> accent.copy(alpha = LIGHT_ALPHA)
        SleepLane.AWAKE -> MaterialTheme.colorScheme.outline.copy(alpha = AWAKE_ALPHA)
    }
}
