package dev.baker272.vitals.core.designsystem.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import dev.baker272.vitals.core.common.ThemePalette

private const val DARK_BACKGROUND_LUMINANCE = 0.5f

/**
 * The accent to show next to [palette] in a picker, in the current light or dark mode. Material You shows the live wallpaper
 * color, so the dot matches what the app will actually use.
 */
@Composable
fun paletteSwatch(palette: ThemePalette): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < DARK_BACKGROUND_LUMINANCE
    val context = LocalContext.current
    return when {
        palette == ThemePalette.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary

        dark -> darkSchemeFor(palette).primary

        else -> lightSchemeFor(palette).primary
    }
}
