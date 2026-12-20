package dev.baker272.vitals.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import dev.baker272.vitals.core.common.ThemePalette

/**
 * App theme. Wraps [MaterialTheme] and provides [VitalsExtendedColors] and [VitalsSpacing] through [VitalsTheme].
 *
 * [palette] defaults to Calm paper (decision D9). [ThemePalette.MATERIAL_YOU] uses the wallpaper colors on Android 12 and
 * later and falls back to Calm paper otherwise. Drift stays violet in every palette.
 */
@Composable
fun VitalsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.CALM_PAPER,
    content: @Composable () -> Unit
) {
    val dynamic = palette == ThemePalette.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val scheme =
        when {
            dynamic && darkTheme -> dynamicDarkColorScheme(context)
            dynamic -> dynamicLightColorScheme(context)
            darkTheme -> darkSchemeFor(palette)
            else -> lightSchemeFor(palette)
        }
    val extended = if (dynamic) dynamicExtended(scheme, darkTheme) else extendedFor(palette, darkTheme)
    CompositionLocalProvider(
        LocalVitalsExtendedColors provides extended,
        LocalVitalsSpacing provides VitalsSpacing()
    ) {
        MaterialTheme(colorScheme = scheme, typography = VitalsTypography, shapes = VitalsShapes, content = content)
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
