package dev.baker272.vitals.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
private const val BRIDGE_ALPHA = 0.5f
private val DASH_ON = 3.dp
private val DASH_OFF = 3.dp

/**
 * A tiny trend line for a card: no axes, no labels, and gaps shown as breaks, with a dashed bridge across a single missing day.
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
    lineColor: Color = MaterialTheme.colorScheme.primary
) {
    val geometry = remember(data) { SparklineGeometry.of(data) }
    Canvas(modifier.size(width, height).clearAndSetSemantics { }) {
        val stroke = Stroke(STROKE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val dash = Stroke(
            STROKE_WIDTH.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON.toPx(), DASH_OFF.toPx()))
        )
        geometry.bridges.forEach { bridge ->
            drawLine(
                lineColor.copy(alpha = BRIDGE_ALPHA),
                Offset(bridge.from.x * size.width, bridge.from.y * size.height),
                Offset(bridge.to.x * size.width, bridge.to.y * size.height),
                strokeWidth = dash.width,
                cap = StrokeCap.Round,
                pathEffect = dash.pathEffect
            )
        }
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
