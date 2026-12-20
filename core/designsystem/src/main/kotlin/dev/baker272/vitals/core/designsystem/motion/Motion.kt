package dev.baker272.vitals.core.designsystem.motion

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

private const val MAX_STAGGER_STEPS = 6
private const val STAGGER_MILLIS = 70L
private const val COUNT_MILLIS = 800
private const val START_SCALE = 0.9f
private const val START_OFFSET_PX = 48f
private val EaseOutCubic = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
private val NumberPattern = Regex("""\d[\d,]*(\.\d+)?""")

/**
 * Whether decorative motion should play. False when the system animator duration scale is 0 ("Remove animations"), so every
 * helper in this file shows its final state at once.
 */
@Composable
fun rememberMotionEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/**
 * Springs the element in from slightly below and smaller, once. [index] staggers neighbours. The state is saved, so scrolling
 * back to the item or rotating the phone does not replay it.
 */
@Composable
fun Modifier.popIn(index: Int = 0): Modifier {
    val enabled = rememberMotionEnabled()
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember(enabled, played) { Animatable(if (played || !enabled) 1f else 0f) }
    LaunchedEffect(progress) {
        if (!played && enabled) {
            delay(index.coerceIn(0, MAX_STAGGER_STEPS) * STAGGER_MILLIS)
            progress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
            played = true
        }
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        val scale = START_SCALE + (1f - START_SCALE) * p
        scaleX = scale
        scaleY = scale
        translationY = (1f - p) * START_OFFSET_PX
    }
}

/**
 * Text whose numbers count up from zero the first time it is shown. The layout is sized for the final text so nothing jumps.
 * Assistive technology reads only the final text.
 */
@Composable
fun CountUpText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val enabled = rememberMotionEnabled()
    var played by rememberSaveable(text) { mutableStateOf(false) }
    val progress = remember(text, enabled, played) { Animatable(if (played || !enabled) 1f else 0f) }
    LaunchedEffect(progress) {
        if (!played && enabled) {
            progress.animateTo(1f, tween(COUNT_MILLIS, easing = EaseOutCubic))
            played = true
        }
    }
    val counting = progress.value < 1f
    Box(modifier) {
        // The final text always lays out (and is what TalkBack reads); it is only hidden while the counter shows on top.
        Text(text, style = style, modifier = if (counting) Modifier.alpha(0f) else Modifier)
        if (counting) Text(countUpText(text, progress.value), style = style, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** [text] with every number scaled by [progress], keeping thousands separators and decimal places. */
internal fun countUpText(text: String, progress: Float): String = NumberPattern.replace(text) { match ->
    val raw = match.value
    val decimals = raw.substringAfter('.', "").length
    val value = raw.replace(",", "").toDouble() * progress
    val grouped = raw.contains(',')
    val pattern = if (grouped) "%,.${decimals}f" else "%.${decimals}f"
    String.format(Locale.US, pattern, value)
}
