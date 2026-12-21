package dev.baker272.vitals.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally

private const val BACK_SCALE = 0.9f
private const val BACK_SLIDE_DIVISOR = 8
private const val FADE_MILLIS = 180

/**
 * Transitions for the navigation host. Going back, which includes the system's predictive back gesture, shrinks and slides
 * the leaving screen off to the right so the screen underneath shows as the gesture progresses. Every destination is opaque
 * (see [opaqueComposable]), so the two screens never show through each other. With animations off, [animated] is false and
 * every transition is instant.
 */
internal class NavTransitions(animated: Boolean) {
    val enter: EnterTransition = if (animated) fadeIn(tween(FADE_MILLIS)) else EnterTransition.None
    val exit: ExitTransition = if (animated) fadeOut(tween(FADE_MILLIS)) else ExitTransition.None
    val popEnter: EnterTransition = enter
    val popExit: ExitTransition = if (animated) {
        scaleOut(targetScale = BACK_SCALE) + slideOutHorizontally { it / BACK_SLIDE_DIVISOR } + fadeOut()
    } else {
        ExitTransition.None
    }
}
