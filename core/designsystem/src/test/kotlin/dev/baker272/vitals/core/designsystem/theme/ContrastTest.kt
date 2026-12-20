package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.pow
import org.junit.Test

/** WCAG 2.x contrast checks for the Calm paper color tokens. Text needs 4.5:1, non-text marks need 3:1. */
class ContrastTest {
    private fun channel(value: Float): Double {
        val v = value.toDouble()
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double = 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    private fun ratio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun check(name: String, foreground: Color, background: Color, minimum: Double) {
        val actual = ratio(foreground, background)
        assertWithMessage("%s contrast %s needs %s", name, "%.2f".format(actual), minimum).that(actual).isAtLeast(minimum)
    }

    private fun checkScheme(label: String, scheme: ColorScheme, extended: VitalsExtendedColors) {
        val text = 4.5
        val mark = 3.0
        check("$label onSurface on surface", scheme.onSurface, scheme.surface, text)
        check("$label onSurfaceVariant on surface", scheme.onSurfaceVariant, scheme.surface, text)
        check("$label onSurface on card", scheme.onSurface, scheme.surfaceContainerLowest, text)
        check("$label onSurfaceVariant on card", scheme.onSurfaceVariant, scheme.surfaceContainerLowest, text)
        check("$label onSurfaceVariant on nav", scheme.onSurfaceVariant, scheme.surfaceContainer, text)
        check("$label onPrimary on primary", scheme.onPrimary, scheme.primary, text)
        check("$label onPrimaryContainer on primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, text)
        check("$label drift pill text", extended.onDriftContainer, extended.driftContainer, text)
        check("$label in range pill text", extended.onInRangeContainer, extended.inRangeContainer, text)
        check("$label onSurfaceVariant on no data pill", scheme.onSurfaceVariant, scheme.surfaceContainerHighest, text)
        check("$label primary mark on surface", scheme.primary, scheme.surface, mark)
        check("$label drift mark on surface", extended.drift, scheme.surface, mark)
        check("$label drift mark on card", extended.drift, scheme.surfaceContainerLowest, mark)
        extended.hero.forEachIndexed { i, stop -> check("$label onHero on hero stop $i", extended.onHero, stop, text) }
        MetricHue.entries.forEach { check("$label ${it.name} hue on card", extended.hue(it), scheme.surfaceContainerLowest, mark) }
        SleepStageHue.entries.forEach { check("$label ${it.name} stage on card", extended.stage(it), scheme.surfaceContainerLowest, mark) }
        extended.categorical.forEachIndexed { i, c -> check("$label categorical $i on card", c, scheme.surfaceContainerLowest, mark) }
        check("$label outline on surface", scheme.outline, scheme.surface, mark)
    }

    @Test
    fun metricCardsAreAaWithWhiteText() {
        MetricHue.entries.forEach { check("${it.name} card base", Color.White, it.cardBase(), 4.5) }
    }

    @Test
    fun lightSchemeMeetsAa() = checkScheme("light", LightColors, LightExtendedColors)

    @Test
    fun darkSchemeMeetsAa() = checkScheme("dark", DarkColors, DarkExtendedColors)

    @Test
    fun duskSchemesMeetAa() {
        checkScheme("dusk light", DuskLight, DuskLightExtended)
        checkScheme("dusk dark", DuskDark, DuskDarkExtended)
    }

    @Test
    fun sunriseSchemesMeetAa() {
        checkScheme("sunrise light", SunriseLight, SunriseLightExtended)
        checkScheme("sunrise dark", SunriseDark, SunriseDarkExtended)
    }
}
