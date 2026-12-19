package dev.baker272.vitals.core.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot matrix for every chart: cover and main widths, light and dark, 100% and 200% font scale.
 * Goldens are recorded by the "Record screenshots" workflow, never locally. All data is synthetic.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ChartScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val steps = MetricCatalog.all.first { it.id == MetricId.STEPS }
    private val weight = MetricCatalog.all.first { it.id == MetricId.WEIGHT }

    @Test fun coverLight() = shoot("cover-light", COVER_WIDTH, dark = false, fontScale = 1f)

    @Test fun coverDark() = shoot("cover-dark", COVER_WIDTH, dark = true, fontScale = 1f)

    @Test fun coverLightLargeText() = shoot("cover-light-200", COVER_WIDTH, dark = false, fontScale = 2f)

    @Test fun coverDarkLargeText() = shoot("cover-dark-200", COVER_WIDTH, dark = true, fontScale = 2f)

    @Test fun mainLight() = shoot("main-light", MAIN_WIDTH, dark = false, fontScale = 1f)

    @Test fun mainDark() = shoot("main-dark", MAIN_WIDTH, dark = true, fontScale = 1f)

    @Test fun mainLightLargeText() = shoot("main-light-200", MAIN_WIDTH, dark = false, fontScale = 2f)

    @Test fun mainDarkLargeText() = shoot("main-dark-200", MAIN_WIDTH, dark = true, fontScale = 2f)

    private fun shoot(name: String, width: Int, dark: Boolean, fontScale: Float) {
        // The window defaults to a small phone, so size it to the gallery or the root capture is clipped.
        RuntimeEnvironment.setQualifiers("w${width}dp-h${GALLERY_HEIGHT}dp")
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) { Gallery(width) }
            }
        }
        composeRule.mainClock.advanceTimeBy(ANIMATION_SETTLE_MS)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/charts-$name.png")
    }

    @Composable
    private fun Gallery(width: Int) {
        val format: (Double) -> String = { "%,.0f".format(Locale.US, it) }
        Column(
            Modifier.size(width.dp, GALLERY_HEIGHT.dp).background(MaterialTheme.colorScheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Section("Normal, bars with usual range") { MetricChart(steps, ChartFixtures.steps, format, locale = Locale.US) }
            Section("Normal, line with usual range") { MetricChart(weight, ChartFixtures.readings, format, locale = Locale.US) }
            Section("Sparse") { MetricChart(weight, ChartFixtures.sparse, format, locale = Locale.US) }
            Section("Gap heavy") { MetricChart(steps, ChartFixtures.gapHeavy, format, locale = Locale.US) }
            Section("Sleep stages") { SleepStageTimeline(ChartFixtures.sleep, locale = Locale.US) }
            Section("Heart rate zones") { ZoneBar(ChartFixtures.zones) }
        }
    }

    @Composable
    private fun Section(title: String, content: @Composable () -> Unit) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        content()
    }

    private companion object {
        const val COVER_WIDTH = 360
        const val MAIN_WIDTH = 740
        const val GALLERY_HEIGHT = 2600
        const val ANIMATION_SETTLE_MS = 2_000L
    }
}
