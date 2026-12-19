package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * App theme, "Calm paper" direction (decision D9). Wraps [MaterialTheme] and provides
 * [VitalsExtendedColors] and [VitalsSpacing] through [VitalsTheme].
 *
 * Dynamic color is intentionally not used so drift and in-range colors stay consistent.
 */
@Composable
fun VitalsTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalVitalsExtendedColors provides if (darkTheme) DarkExtendedColors else LightExtendedColors,
        LocalVitalsSpacing provides VitalsSpacing()
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = VitalsTypography,
            shapes = VitalsShapes,
            content = content
        )
    }
}

/** Accessors for theme values that [MaterialTheme] does not carry. */
object VitalsTheme {
    /** Drift, in-range and band colors. */
    val colors: VitalsExtendedColors
        @Composable @ReadOnlyComposable
        get() = LocalVitalsExtendedColors.current

    /** Spacing tokens. */
    val spacing: VitalsSpacing
        @Composable @ReadOnlyComposable
        get() = LocalVitalsSpacing.current
}
