package dev.baker272.vitals.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val TimelineHeight: Dp = 140.dp
private val LineWidth: Dp = 2.dp
private val DotRadius: Dp = 2.dp
private val GridWidth: Dp = 1.dp
private const val GRID_ALPHA = 0.5f

/** Text for the workout heart rate chart. */
object HeartRateText {
    /**
     * For example "Heart rate during the workout, 92 to 171 bpm over 42 min. Gaps are times the watch took no reading."
     * Describes only.
     */
    fun summary(trace: HeartRateTrace): String {
        if (trace.isEmpty) return "Heart rate during the workout, no readings."
        return "Heart rate during the workout, ${trace.minBpm} to ${trace.maxBpm} bpm over ${SleepText.duration(trace.length)}. " +
            "Gaps are times the watch took no reading."
    }
}

/**
 * Heart rate across one workout as a line with the lowest and highest bpm marked at the left and the elapsed time under it.
 *
 * Holes in the data are left open, never joined. The line uses the theme accent, with no red or alarm styling. The whole
 * chart is one TalkBack node carrying [HeartRateText.summary].
 */
@Composable
fun HeartRateTimeline(trace: HeartRateTrace, modifier: Modifier = Modifier) {
    val summary = remember(trace) { HeartRateText.summary(trace) }
    val accent = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = GRID_ALPHA)
    val labelStyle = MaterialTheme.typography.labelMedium
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary }) {
        Text("${trace.maxBpm} bpm", style = labelStyle, color = labelColor)
        Canvas(Modifier.fillMaxWidth().height(TimelineHeight)) {
            val gridStroke = GridWidth.toPx()
            drawLine(grid, Offset(0f, 0f), Offset(size.width, 0f), gridStroke)
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), gridStroke)
            val stroke = Stroke(LineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            trace.lines.forEach { line ->
                val path = Path()
                line.forEachIndexed { index, point ->
                    val x = point.x * size.width
                    val y = point.y * size.height
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, accent, style = stroke)
            }
            trace.dots.forEach { dot ->
                drawCircle(accent, DotRadius.toPx(), Offset(dot.x * size.width, dot.y * size.height))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${trace.minBpm} bpm", style = labelStyle, color = labelColor)
            Text(SleepText.duration(trace.length), style = labelStyle, color = labelColor)
        }
    }
}
