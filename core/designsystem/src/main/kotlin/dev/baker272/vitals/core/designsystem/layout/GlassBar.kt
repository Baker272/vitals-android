package dev.baker272.vitals.core.designsystem.layout

import android.os.Build
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.motion.rememberMotionEnabled
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

private const val TINT_ALPHA = 0.62f
private const val NOISE = 0.04f
private val BlurRadius = 24.dp

/**
 * Height of the frosted bottom bar that floats over the content, zero when there is no such bar. Scrolling screens add it
 * as bottom padding inside their scroll container, so the last item can scroll clear of the bar.
 */
val LocalGlassBarHeight: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/** Bottom padding that keeps content clear of the frosted bar. Apply it inside the scroll container. */
@Composable
fun Modifier.glassBarPadding(): Modifier = padding(bottom = LocalGlassBarHeight.current)

/** The bar height as a plain [Dp], for `contentPadding` values. */
@Composable
fun glassBarHeight(): Dp = LocalGlassBarHeight.current

/**
 * Whether bars may use backdrop blur. Off when the system removes animations, standing in for "reduce transparency", which
 * Android has no setting for. The bar then falls back to a solid surface.
 */
@Composable
fun rememberGlassEnabled(): Boolean = rememberMotionEnabled() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Frosted backdrop blur of everything captured by [state], tinted with the surface color. */
@Composable
fun Modifier.glassBackground(state: HazeState): Modifier {
    val tint: Color = MaterialTheme.colorScheme.surface
    val style = remember(tint) {
        HazeBlurStyle {
            blurRadius(BlurRadius)
            noiseFactor(NOISE)
            colorEffects(listOf(HazeColorEffect.tint(tint.copy(alpha = TINT_ALPHA))))
        }
    }
    return hazeBlur(input = HazeInput.Sources(state), style = style)
}
