package dev.baker272.vitals.core.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.motion.rememberMotionEnabled
import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

private val DonutSize = 200.dp
private const val RING_THICKNESS_SHARE = 0.09f
private const val HIT_INNER_SHARE = 0.75f
private const val SELECTED_GROWTH = 1.25f
private const val DRAW_IN_MILLIS = 800
private const val MAX_CENTER_FONT_SCALE = 1.3f
private const val RAMP_MIN_ALPHA = 0.35f
private const val NEUTRAL_ALPHA = 0.5f
private const val START_ANGLE = -90f
private const val FULL_TURN = 360f
private const val CENTER_SHARE = 0.6f
private val KeyGap = 8.dp
private val KeyDot = 10.dp
private val LegendRowMinHeight = 32.dp

/**
 * A donut of [content], drawn on a Canvas. The ring draws in clockwise on first show (instantly when the system animation
 * scale is off). Tapping a slice puts its label and value in the middle, tapping the hole or empty space clears it. The
 * whole chart is one TalkBack node carrying [DonutContent.summary], and a legend below lists every slice in text.
 */
@Composable
fun DonutChart(content: DonutContent, modifier: Modifier = Modifier) {
    // Keyed on the summary text so the saved state follows the data, and survives fold, unfold and rotation.
    var selected by rememberSaveable(content.summary) { mutableStateOf<Int?>(null) }
    val progress = rememberDrawIn(content.summary)
    val arcs = remember(content) { DonutGeometry.arcs(content.slices) }
    val colors = content.slices.map { sliceColor(it.color) }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = content.summary }) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(DonutSize), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.size(DonutSize).pointerInput(arcs) {
                    detectTapGestures { tap ->
                        val radius = size.width / 2f
                        val hit = DonutGeometry.sliceAt(
                            tap.x - radius,
                            tap.y - radius,
                            radius * HIT_INNER_SHARE,
                            radius,
                            arcs
                        )
                        selected = if (hit == selected) null else hit
                    }
                }
            ) {
                val thickness = size.minDimension * RING_THICKNESS_SHARE
                val inset = thickness * SELECTED_GROWTH / 2f
                val topLeft = Offset(inset, inset)
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                // Slices cover the whole turn, so the track only shows when there is nothing to draw. The gaps between slices
                // stay the page background.
                if (arcs.isEmpty()) drawArc(track, 0f, FULL_TURN, false, topLeft, arcSize, style = Stroke(thickness))
                arcs.forEach { arc ->
                    val width = if (arc.index == selected) thickness * SELECTED_GROWTH else thickness
                    drawArc(
                        colors[arc.index],
                        START_ANGLE + arc.startDegrees * progress.value,
                        arc.sweepDegrees * progress.value,
                        false,
                        topLeft,
                        arcSize,
                        style = Stroke(width, cap = StrokeCap.Butt)
                    )
                }
            }
            DonutCenter(content, selected?.let { content.slices[it] })
        }
        Legend(content.slices, colors)
    }
}

@Composable
private fun DonutCenter(content: DonutContent, slice: DonutSlice?) {
    // Large text stays large, but the hole is a fixed size, so the middle stops growing at 1.3 times.
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(MAX_CENTER_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.size(DonutSize * CENTER_SHARE)) {
            Text(
                slice?.valueText ?: content.centerValue,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Text(
                slice?.label ?: content.centerLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Legend(slices: List<DonutSlice>, colors: List<Color>) {
    Column(Modifier.fillMaxWidth()) {
        slices.forEachIndexed { i, slice ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = LegendRowMinHeight),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    Canvas(Modifier.size(KeyDot)) { drawCircle(colors[i]) }
                    Text(slice.label, style = MaterialTheme.typography.bodyMedium)
                }
                Text(slice.valueText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * The draw-in progress, 0 to 1. It plays once per [key]: the played flag is saved, so a fold, rotation or coming back to the
 * screen shows the finished ring, and so does turning system animations off.
 */
@Composable
internal fun rememberDrawIn(key: String): Animatable<Float, AnimationVector1D> {
    val enabled = rememberMotionEnabled()
    var played by rememberSaveable(key) { mutableStateOf(false) }
    val progress = remember(key, enabled, played) { Animatable(if (played || !enabled) 1f else 0f) }
    LaunchedEffect(progress) {
        if (!played && enabled) {
            progress.animateTo(1f, tween(DRAW_IN_MILLIS, easing = FastOutSlowInEasing))
            played = true
        }
    }
    return progress
}

/** Theme color for a [SliceColor]. */
@Composable
internal fun sliceColor(color: SliceColor): Color {
    val colors = VitalsTheme.colors
    return when (color) {
        is SliceColor.Category -> colors.categorical[color.index.mod(colors.categorical.size)]

        is SliceColor.Stage -> colors.stage(color.stage)

        is SliceColor.Ramp ->
            colors.hue(MetricHue.HEART_RATE).copy(
                alpha =
                    RAMP_MIN_ALPHA + (1f - RAMP_MIN_ALPHA) * color.step / (color.steps - 1).coerceAtLeast(1)
            )

        SliceColor.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = NEUTRAL_ALPHA)
    }
}
