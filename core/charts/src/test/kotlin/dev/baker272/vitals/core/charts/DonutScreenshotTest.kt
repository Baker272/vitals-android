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
import dev.baker272.vitals.core.model.HeartRateBand
import java.time.Duration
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
class DonutScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test fun coverLight() = shoot("cover-light", COVER_WIDTH, dark = false, fontScale = 1f)

    @Test fun coverDark() = shoot("cover-dark", COVER_WIDTH, dark = true, fontScale = 1f)

    @Test fun coverLightLargeText() = shoot("cover-light-200", COVER_WIDTH, dark = false, fontScale = 2f)

    @Test fun coverDarkLargeText() = shoot("cover-dark-200", COVER_WIDTH, dark = true, fontScale = 2f)

    @Test fun mainLight() = shoot("main-light", MAIN_WIDTH, dark = false, fontScale = 1f)

    @Test fun mainDark() = shoot("main-dark", MAIN_WIDTH, dark = true, fontScale = 1f)

    @Test fun mainLightLargeText() = shoot("main-light-200", MAIN_WIDTH, dark = false, fontScale = 2f)

    @Test fun mainDarkLargeText() = shoot("main-dark-200", MAIN_WIDTH, dark = true, fontScale = 2f)

    private fun shoot(name: String, width: Int, dark: Boolean, fontScale: Float) {
        RuntimeEnvironment.setQualifiers("w${width}dp-h${GALLERY_HEIGHT}dp")
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) { Gallery(width) }
            }
        }
        composeRule.mainClock.advanceTimeBy(ANIMATION_SETTLE_MS)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/donut-$name.png")
    }

    @Composable
    private fun Gallery(width: Int) {
        val format: (Double) -> String = { "%,.0f".format(Locale.US, it) }
        val ring = UsualRingContent("Steps today", 7420.0, 6200.0, 8600.0, "7,420", "steps so far", "Usual range 6,200 to 8,600")
        val zoned = DonutSlices.heartRateBands(
            listOf(
                HeartRateBand(null, 95, null, Duration.ofHours(8)),
                HeartRateBand(95, 114, 1, Duration.ofHours(4)),
                HeartRateBand(114, 133, 2, Duration.ofMinutes(90)),
                HeartRateBand(133, 152, 3, Duration.ofMinutes(25)),
                HeartRateBand(152, 171, 4, Duration.ofMinutes(10))
            )
        )
        val plain = DonutSlices.heartRateBands(
            listOf(
                HeartRateBand(null, 60, null, Duration.ofHours(2)),
                HeartRateBand(60, 80, null, Duration.ofHours(8)),
                HeartRateBand(80, 100, null, Duration.ofHours(3)),
                HeartRateBand(100, 120, null, Duration.ofMinutes(60)),
                HeartRateBand(120, 140, null, Duration.ofMinutes(20))
            )
        )
        val parts = DonutSlices.partsOfDay("Steps today", "steps", PartsOfDay(2800.0, 3600.0, 1020.0), format)
        Column(
            Modifier.size(width.dp, GALLERY_HEIGHT.dp).background(MaterialTheme.colorScheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            UsualRing(ring)
            DonutChart(parts)
            DonutChart(zoned)
            DonutChart(plain)
            DonutChart(DonutSlices.sleep(ChartFixtures.sleep))
        }
    }

    private companion object {
        const val COVER_WIDTH = 360
        const val MAIN_WIDTH = 840
        const val GALLERY_HEIGHT = 2900
        const val ANIMATION_SETTLE_MS = 2_000L
    }
}
