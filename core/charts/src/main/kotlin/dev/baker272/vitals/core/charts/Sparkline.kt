package dev.baker272.vitals.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SPARKLINE_WIDTH = 72.dp
private val SPARKLINE_HEIGHT = 28.dp
private val STROKE_WIDTH = 2.dp
private val DOT_RADIUS = 2.dp
private const val BAND_ALPHA = 0.5f

/**
 * A tiny trend line for a card: no axes, no labels, a faint band for the usual range when [data] has one, and gaps shown
 * as breaks.
 *
 * It is decorative. The card around it already says the same thing in words, so it is hidden from accessibility services.
 * It is drawn on a plain Canvas so it stays cheap while a list scrolls.
 */
@Composable
fun Sparkline(
    data: ChartData,
    modifier: Modifier = Modifier,
    width: Dp = SPARKLINE_WIDTH,
    height: Dp = SPARKLINE_HEIGHT,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    bandColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = BAND_ALPHA)
) {
    val geometry = remember(data) { SparklineGeometry.of(data) }
    Canvas(modifier.size(width, height).clearAndSetSemantics { }) {
        geometry.band?.let { band ->
            drawRect(
                bandColor,
                topLeft = Offset(0f, band.start * size.height),
                size = Size(size.width, (band.endInclusive - band.start) * size.height)
            )
        }
        val stroke = Stroke(STROKE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        geometry.lines.forEach { line ->
            val path = Path()
            line.forEachIndexed { index, point ->
                val x = point.x * size.width
                val y = point.y * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, lineColor, style = stroke)
        }
        geometry.dots.forEach { dot ->
            drawCircle(lineColor, DOT_RADIUS.toPx(), Offset(dot.x * size.width, dot.y * size.height))
        }
    }
}
