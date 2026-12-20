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
    val usualRangeBand: Color,
    /** Gradient stops behind hero cards. Text on them uses [onHero]. */
    val hero: List<Color>,
    val onHero: Color,
    private val hues: Map<MetricHue, Color>,
    private val stages: Map<SleepStageHue, Color>,
    /** Distinct colors for slices of one chart, in order of use. */
    val categorical: List<Color>
) {
    /** The color [metric] keeps everywhere. */
    fun hue(metric: MetricHue): Color = hues.getValue(metric)

    /** The color of a sleep [stage]. */
    fun stage(stage: SleepStageHue): Color = stages.getValue(stage)
}

/** Teal into blue into indigo. White text keeps 4.5:1 on every stop. */
internal val HeroStops = listOf(Color(0xFF0B7F74), Color(0xFF2455C8), Color(0xFF5B4DD8))

internal val LightExtendedColors = VitalsExtendedColors(
    drift = Color(0xFF6D5AA6),
    driftContainer = Color(0xFFEBE6F6),
    onDriftContainer = Color(0xFF4D3F82),
    inRangeContainer = Color(0xFFD4F2EE),
    onInRangeContainer = Color(0xFF0B5A52),
    usualRangeBand = Color(0xFFCDEBE6),
    hero = HeroStops,
    onHero = Color.White,
    hues = LightHues,
    stages = LightStages,
    categorical = LightCategorical
)

internal val DarkExtendedColors = VitalsExtendedColors(
    drift = Color(0xFFB4A6E6),
    driftContainer = Color(0xFF35305A),
    onDriftContainer = Color(0xFFD8D0F5),
    inRangeContainer = Color(0xFF123A36),
    onInRangeContainer = Color(0xFF9BE8DC),
    usualRangeBand = Color(0xFF1D3B3A),
    hero = HeroStops,
    onHero = Color.White,
    hues = DarkHues,
    stages = DarkStages,
    categorical = DarkCategorical
)

internal val LocalVitalsExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/** Light "Calm paper" scheme. A cool paper page with white cards and a teal accent. */
internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF0B7F74),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4F2EE),
    onPrimaryContainer = Color(0xFF0B5A52),
    secondary = Color(0xFF0B7F74),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD4F2EE),
    onSecondaryContainer = Color(0xFF0B5A52),
    tertiary = Color(0xFF0B7F74),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD4F2EE),
    onTertiaryContainer = Color(0xFF0B5A52),
    background = Color(0xFFF1F5F8),
    onBackground = Color(0xFF14202A),
    surface = Color(0xFFF1F5F8),
    onSurface = Color(0xFF14202A),
    onSurfaceVariant = Color(0xFF566570),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFE6ECF1),
    surfaceContainerHigh = Color(0xFFE6ECF1),
    surfaceContainerHighest = Color(0xFFDCE4EA),
    outline = Color(0xFF6F7C86),
    outlineVariant = Color(0xFFCFD8DF)
)

/** Dark "Calm paper" scheme. Cool near-black page, clearly lighter cards, never pure black. */
internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF2BB3A0),
    onPrimary = Color(0xFF05231F),
    primaryContainer = Color(0xFF123A36),
    onPrimaryContainer = Color(0xFF9BE8DC),
    secondary = Color(0xFF2BB3A0),
    onSecondary = Color(0xFF05231F),
    secondaryContainer = Color(0xFF123A36),
    onSecondaryContainer = Color(0xFF9BE8DC),
    tertiary = Color(0xFF2BB3A0),
    onTertiary = Color(0xFF05231F),
    tertiaryContainer = Color(0xFF123A36),
    onTertiaryContainer = Color(0xFF9BE8DC),
    background = Color(0xFF0D1114),
    onBackground = Color(0xFFF3F6F8),
    surface = Color(0xFF0D1114),
    onSurface = Color(0xFFF3F6F8),
    onSurfaceVariant = Color(0xFFA4B0B8),
    surfaceContainerLowest = Color(0xFF1A2229),
    surfaceContainerLow = Color(0xFF1A2229),
    surfaceContainer = Color(0xFF141A1F),
    surfaceContainerHigh = Color(0xFF222C34),
    surfaceContainerHighest = Color(0xFF2B3640),
    outline = Color(0xFF7B8892),
    outlineVariant = Color(0xFF2F3B44)
)
