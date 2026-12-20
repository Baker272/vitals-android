package dev.baker272.vitals.core.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

private val RingSize = 200.dp
private const val CENTER_SHARE = 0.55f
private val KeyGap = 6.dp
private val KeyDot = 10.dp
private val KeyRowGap = 16.dp
private const val OUTER_THICKNESS_SHARE = 0.09f
private const val INNER_THICKNESS_SHARE = 0.05f
private const val INNER_INSET_SHARE = 0.02f
private const val USUAL_ALPHA = 0.3f
private const val DRAW_IN_MILLIS = 800
private const val MAX_CENTER_FONT_SCALE = 1.3f
private const val START_ANGLE = -90f
private const val FULL_TURN = 360f

/** Values for [UsualRing], all in one unit. [valueText] and [usualText] are what the ring says, already formatted. */
data class UsualRingContent(
    val title: String,
    val value: Double,
    val usualLow: Double,
    val usualHigh: Double,
    val valueText: String,
    val centerLabel: String,
    val usualText: String,
    val centerValue: String = valueText
) {
    /** True when [value] sits inside the usual range. */
    val inside: Boolean get() = value in usualLow..usualHigh

    /** For example "Steps today 7,420. Your usual range by this time of day is 6,200 to 8,600. You are inside it." */
    val summary: String
        get() {
            val place = when {
                value < usualLow -> "You are below it."
                value > usualHigh -> "You are above it."
                else -> "You are inside it."
            }
            return "$title $valueText. $usualText. $place"
        }
}

/**
 * A ring that compares one value with the owner's usual range: a wide pale arc is the usual range, a thinner arc is today.
 * Today uses the calm drift violet when it is outside the range, never an alarm color. Draws in clockwise, instantly when
 * the system animation scale is off. One TalkBack node carrying [UsualRingContent.summary].
 */
@Composable
fun UsualRing(content: UsualRingContent, modifier: Modifier = Modifier) {
    val progress = remember(content) { Animatable(0f) }
    LaunchedEffect(content) { progress.animateTo(1f, tween(DRAW_IN_MILLIS, easing = FastOutSlowInEasing)) }
    val fractions = remember(content) { DonutGeometry.ringFractions(content.value, content.usualLow, content.usualHigh) }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val accent = MaterialTheme.colorScheme.primary
    val todayColor: Color = if (content.inside) accent else VitalsTheme.colors.drift
    val usualColor = accent.copy(alpha = USUAL_ALPHA)
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = content.summary }) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(RingSize), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(RingSize)) {
                val outer = size.minDimension * OUTER_THICKNESS_SHARE
                val inner = size.minDimension * INNER_THICKNESS_SHARE
                val outerInset = outer / 2f
                val innerInset = outer + size.minDimension * INNER_INSET_SHARE + inner / 2f
                drawRing(track, outer, outerInset, 0f, 1f)
                drawRing(usualColor, outer, outerInset, fractions.usualStart, fractions.usualEnd)
                drawRing(todayColor, inner, innerInset, 0f, fractions.value * progress.value)
            }
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_CENTER_FONT_SCALE))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.size(RingSize * CENTER_SHARE)) {
                    Text(content.centerValue, style = MaterialTheme.typography.headlineSmall, maxLines = 1, textAlign = TextAlign.Center)
                    Text(
                        content.centerLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        RingLegend(todayColor, usualColor, content)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRing(
    color: Color,
    thickness: Float,
    inset: Float,
    fromFraction: Float,
    toFraction: Float
) {
    if (toFraction <= fromFraction) return
    drawArc(
        color,
        START_ANGLE + DonutGeometry.degrees(fromFraction),
        DonutGeometry.degrees(toFraction - fromFraction).coerceAtMost(FULL_TURN),
        false,
        Offset(inset, inset),
        Size(size.width - inset * 2, size.height - inset * 2),
        style = Stroke(thickness)
    )
}

@Composable
private fun RingLegend(today: Color, usual: Color, content: UsualRingContent) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KeyRowGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendKey(today, "Today")
        LegendKey(usual, content.usualText)
    }
}

@Composable
private fun LegendKey(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
        Canvas(Modifier.size(KeyDot)) { drawCircle(color) }
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
