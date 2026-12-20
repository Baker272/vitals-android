package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import dev.baker272.vitals.core.common.ThemePalette

/** The fixed (non dynamic) light scheme for [palette]. Material You falls back to Calm paper when dynamic color is unavailable. */
internal fun lightSchemeFor(palette: ThemePalette): ColorScheme = when (palette) {
    ThemePalette.DUSK -> DuskLight
    ThemePalette.SUNRISE -> SunriseLight
    ThemePalette.CALM_PAPER, ThemePalette.MATERIAL_YOU -> LightColors
}

/** The fixed (non dynamic) dark scheme for [palette]. */
internal fun darkSchemeFor(palette: ThemePalette): ColorScheme = when (palette) {
    ThemePalette.DUSK -> DuskDark
    ThemePalette.SUNRISE -> SunriseDark
    ThemePalette.CALM_PAPER, ThemePalette.MATERIAL_YOU -> DarkColors
}

/** Extended colors for [palette]. Drift stays violet in every palette. */
internal fun extendedFor(palette: ThemePalette, dark: Boolean): VitalsExtendedColors = when (palette) {
    ThemePalette.DUSK -> if (dark) DuskDarkExtended else DuskLightExtended
    ThemePalette.SUNRISE -> if (dark) SunriseDarkExtended else SunriseLightExtended
    ThemePalette.CALM_PAPER, ThemePalette.MATERIAL_YOU -> if (dark) DarkExtendedColors else LightExtendedColors
}

/** Extended colors that follow a dynamic [scheme], with the usual violet drift. */
internal fun dynamicExtended(scheme: ColorScheme, dark: Boolean): VitalsExtendedColors {
    val base = if (dark) DarkExtendedColors else LightExtendedColors
    return base.copy(
        inRangeContainer = scheme.primaryContainer,
        onInRangeContainer = scheme.onPrimaryContainer,
        usualRangeBand = scheme.primaryContainer
    )
}

internal val DuskLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF4658B8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE1F5),
    onPrimaryContainer = Color(0xFF2A3478),
    background = Color(0xFFEEF0F6),
    onBackground = Color(0xFF1B1F33),
    surface = Color(0xFFEEF0F6),
    onSurface = Color(0xFF1B1F33),
    onSurfaceVariant = Color(0xFF565B75),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFE6E8F2),
    surfaceContainerHigh = Color(0xFFE6E8F2),
    surfaceContainerHighest = Color(0xFFDFE2EE),
    outline = Color(0xFF767B95),
    outlineVariant = Color(0xFFD5D8E6)
)

internal val DuskDark: ColorScheme = darkColorScheme(
    primary = Color(0xFF9AA8F5),
    onPrimary = Color(0xFF12163A),
    primaryContainer = Color(0xFF2A2F52),
    onPrimaryContainer = Color(0xFFD5DBFF),
    background = Color(0xFF12141F),
    onBackground = Color(0xFFE8EAF6),
    surface = Color(0xFF12141F),
    onSurface = Color(0xFFE8EAF6),
    onSurfaceVariant = Color(0xFFA6AAC4),
    surfaceContainerLowest = Color(0xFF1B1E2E),
    surfaceContainerLow = Color(0xFF1B1E2E),
    surfaceContainer = Color(0xFF171A28),
    surfaceContainerHigh = Color(0xFF242839),
    surfaceContainerHighest = Color(0xFF2C3044),
    outline = Color(0xFF8186A3),
    outlineVariant = Color(0xFF2E3248)
)

internal val SunriseLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF0B7078),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5ECE9),
    onPrimaryContainer = Color(0xFF0A4A50),
    background = Color(0xFFFBF3E8),
    onBackground = Color(0xFF2A2118),
    surface = Color(0xFFFBF3E8),
    onSurface = Color(0xFF2A2118),
    onSurfaceVariant = Color(0xFF675B4D),
    surfaceContainerLowest = Color(0xFFFFFAF2),
    surfaceContainerLow = Color(0xFFFFFAF2),
    surfaceContainer = Color(0xFFF4EADB),
    surfaceContainerHigh = Color(0xFFF4EADB),
    surfaceContainerHighest = Color(0xFFEDE1CE),
    outline = Color(0xFF8A7C69),
    outlineVariant = Color(0xFFE6DAC6)
)

internal val SunriseDark: ColorScheme = darkColorScheme(
    primary = Color(0xFF5CC7CC),
    onPrimary = Color(0xFF07292B),
    primaryContainer = Color(0xFF1F3A3B),
    onPrimaryContainer = Color(0xFFB8ECEE),
    background = Color(0xFF1A1613),
    onBackground = Color(0xFFF3ECE3),
    surface = Color(0xFF1A1613),
    onSurface = Color(0xFFF3ECE3),
    onSurfaceVariant = Color(0xFFB0A596),
    surfaceContainerLowest = Color(0xFF241E19),
    surfaceContainerLow = Color(0xFF241E19),
    surfaceContainer = Color(0xFF1E1915),
    surfaceContainerHigh = Color(0xFF2B2520),
    surfaceContainerHighest = Color(0xFF342D27),
    outline = Color(0xFF8C8172),
    outlineVariant = Color(0xFF39322A)
)

private val DriftLight = Color(0xFF6D5AA6)
private val DriftDark = Color(0xFFB4A6E6)

internal val DuskLightExtended = LightExtendedColors.copy(
    drift = Color(0xFF7A4F9E),
    inRangeContainer = Color(0xFFDDE1F5),
    onInRangeContainer = Color(0xFF2A3478),
    usualRangeBand = Color(0xFFDDE1F5)
)
internal val DuskDarkExtended = DarkExtendedColors.copy(
    drift = Color(0xFFD2A5EC),
    inRangeContainer = Color(0xFF2A2F52),
    onInRangeContainer = Color(0xFFD5DBFF),
    usualRangeBand = Color(0xFF2A2F52)
)
internal val SunriseLightExtended = LightExtendedColors.copy(
    drift = DriftLight,
    inRangeContainer = Color(0xFFD5ECE9),
    onInRangeContainer = Color(0xFF0A4A50),
    usualRangeBand = Color(0xFFD5ECE9)
)
internal val SunriseDarkExtended = DarkExtendedColors.copy(
    drift = DriftDark,
    inRangeContainer = Color(0xFF1F3A3B),
    onInRangeContainer = Color(0xFFB8ECEE),
    usualRangeBand = Color(0xFF1F3A3B)
)
