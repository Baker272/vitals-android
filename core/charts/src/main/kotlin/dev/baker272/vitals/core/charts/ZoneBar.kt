package dev.baker272.vitals.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val BarHeight: Dp = 16.dp
private val RowMinHeight: Dp = 32.dp
private val BarCorner: Dp = 4.dp
private val SegmentGap: Dp = 2.dp
private const val MIN_ALPHA = 0.3f
private const val NEUTRAL_ALPHA = 0.5f
private const val ALPHA_STEP = 0.175f

/**
 * Time in each heart rate zone as one stacked bar with a legend of zone, bpm range and time.
 *
 * Zones are tones of the theme accent, darker for higher zones, with no red or alarm styling. The legend carries the
 * numbers, so color is never the only signal. The whole thing is one TalkBack node carrying [ZoneText.summary].
 */
@Composable
fun ZoneBar(breakdown: ZoneBreakdown, modifier: Modifier = Modifier) {
    val summary = remember(breakdown) { ZoneText.summary(breakdown) }
    val accent = MaterialTheme.colorScheme.primary
    val neutral = MaterialTheme.colorScheme.outline.copy(alpha = NEUTRAL_ALPHA)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val total = breakdown.total.toMillis().toFloat()
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary }) {
        Canvas(Modifier.fillMaxWidth().height(BarHeight)) {
            val corner = CornerRadius(BarCorner.toPx())
            drawRoundRect(track, Offset.Zero, size, corner)
            var left = 0f
            val gap = SegmentGap.toPx()
            breakdown.slices.forEachIndexed { i, slice ->
                val width = if (total > 0f) slice.duration.toMillis() / total * size.width else 0f
                if (width > 0f) {
                    drawRoundRect(
                        if (slice.number == 0) {
                            neutral
                        } else {
                            accent.copy(alpha = (MIN_ALPHA + ALPHA_STEP * i).coerceAtMost(1f))
                        },
                        Offset(left, 0f),
                        Size((width - gap).coerceAtLeast(1f), size.height),
                        corner
                    )
                }
                left += width
            }
        }
        breakdown.slices.forEach { slice ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = RowMinHeight),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(slice.line, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (slice.duration.isZero) "None" else SleepText.duration(slice.duration),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
