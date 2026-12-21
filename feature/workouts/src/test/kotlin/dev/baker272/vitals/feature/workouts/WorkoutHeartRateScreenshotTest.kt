package dev.baker272.vitals.feature.workouts

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Workout detail with the heart rate chart at the cover display size, as plain bpm bands and as zones, with synthetic readings.
 * Goldens are recorded by the `Record screenshots` workflow and live in `src/test/snapshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h2000dp-xhdpi")
class WorkoutHeartRateScreenshotTest {
    private val bands = WorkoutsScreenshotFixture.detailWithHeartRate
    private val zones = WorkoutsScreenshotFixture.detailWithZones

    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, state: WorkoutsUiState, dark: Boolean, fontScale: Float) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        WorkoutsContent(state, onOpen = {}, onClose = {})
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/snapshots/workouts_$name.png")
    }

    @Test fun bandsLight100() = capture(
        "heartRateBands_light_100",
        bands,
        dark = false,
        fontScale = 1f
    )

    @Test fun bandsDark100() = capture(
        "heartRateBands_dark_100",
        bands,
        dark = true,
        fontScale = 1f
    )

    @Test fun zonesLight100() = capture("heartRateZones_light_100", zones, dark = false, fontScale = 1f)

    @Test fun zonesLight200() = capture("heartRateZones_light_200", zones, dark = false, fontScale = 2f)
}
