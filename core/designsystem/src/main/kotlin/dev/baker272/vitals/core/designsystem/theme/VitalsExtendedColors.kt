package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colors the Material 3 scheme has no slot for: drift, in-range and the usual-range band.
 *
 * Drift is deliberately violet, never red. Health values must not read as alarms.
 */
@Immutable
data class VitalsExtendedColors(
    val drift: Color,
    val driftContainer: Color,
    val onDriftContainer: Color,
    val inRangeContainer: Color,
    val onInRangeContainer: Color,
    val usualRangeBand: Color
)

internal val LightExtendedColors = VitalsExtendedColors(
    drift = Color(0xFF6D5AA6),
    driftContainer = Color(0xFFEBE6F6),
    onDriftContainer = Color(0xFF4D3F82),
    inRangeContainer = Color(0xFFE3EEE6),
    onInRangeContainer = Color(0xFF2F5A44),
    usualRangeBand = Color(0xFFDFE9E1)
)

internal val DarkExtendedColors = VitalsExtendedColors(
    drift = Color(0xFFB4A6E6),
    driftContainer = Color(0xFF35305A),
    onDriftContainer = Color(0xFFD8D0F5),
    inRangeContainer = Color(0xFF2C3A31),
    onInRangeContainer = Color(0xFFBFE0CC),
    usualRangeBand = Color(0xFF2C3A31)
)

internal val LocalVitalsExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/** Light "Calm paper" scheme. Surfaces are warm off-white, cards are white. */
internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF4F7A63),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3EEE6),
    onPrimaryContainer = Color(0xFF2F5A44),
    background = Color(0xFFFAF7F2),
    onBackground = Color(0xFF25231F),
    surface = Color(0xFFFAF7F2),
    onSurface = Color(0xFF25231F),
    onSurfaceVariant = Color(0xFF6A655C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3EFE8),
    surfaceContainerHigh = Color(0xFFF3EFE8),
    surfaceContainerHighest = Color(0xFFEDE8DE),
    outline = Color(0xFF8A8478),
    outlineVariant = Color(0xFFE5DFD3)
)

/** Dark "Calm paper" scheme. Warm near-black, never pure black. */
internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF8FC2A4),
    onPrimary = Color(0xFF14201A),
    primaryContainer = Color(0xFF2C3A31),
    onPrimaryContainer = Color(0xFFBFE0CC),
    background = Color(0xFF1B1A17),
    onBackground = Color(0xFFF1EDE4),
    surface = Color(0xFF1B1A17),
    onSurface = Color(0xFFF1EDE4),
    onSurfaceVariant = Color(0xFFAAA498),
    surfaceContainerLowest = Color(0xFF25231F),
    surfaceContainerLow = Color(0xFF25231F),
    surfaceContainer = Color(0xFF1F1D1A),
    surfaceContainerHigh = Color(0xFF2B2924),
    surfaceContainerHighest = Color(0xFF33312B),
    outline = Color(0xFF857F73),
    outlineVariant = Color(0xFF37342D)
)
