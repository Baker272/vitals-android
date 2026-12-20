package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

private const val HERO_BLEND = 0.18f

/** The far end of the hero gradient. Close to the container color so text on top keeps AA contrast. */
internal fun heroEnd(scheme: ColorScheme): Color = lerp(scheme.primaryContainer, scheme.primary, HERO_BLEND)

/** The gradient behind a hero card. Text on it uses `onPrimaryContainer`. */
@Composable
fun heroBrush(): Brush {
    val scheme = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(scheme.primaryContainer, heroEnd(scheme)))
}
