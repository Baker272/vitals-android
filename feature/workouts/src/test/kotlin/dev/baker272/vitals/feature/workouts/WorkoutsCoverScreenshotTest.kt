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
 * Workouts at the cover display size (list, then detail), light and dark, 100% and 200% font scale, with synthetic workouts.
 * Goldens are recorded by the `Record screenshots` workflow and live in `src/test/snapshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h2000dp-xhdpi")
class WorkoutsCoverScreenshotTest {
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

    @Test fun coverListLight100() = capture("coverList_light_100", WorkoutsScreenshotFixture.list, dark = false, fontScale = 1f)

    @Test fun coverListLight200() = capture("coverList_light_200", WorkoutsScreenshotFixture.list, dark = false, fontScale = 2f)

    @Test fun coverListDark100() = capture("coverList_dark_100", WorkoutsScreenshotFixture.list, dark = true, fontScale = 1f)

    @Test fun coverListDark200() = capture("coverList_dark_200", WorkoutsScreenshotFixture.list, dark = true, fontScale = 2f)

    @Test fun coverDetailLight100() = capture("coverDetail_light_100", WorkoutsScreenshotFixture.detail, dark = false, fontScale = 1f)

    @Test fun coverDetailLight200() = capture("coverDetail_light_200", WorkoutsScreenshotFixture.detail, dark = false, fontScale = 2f)

    @Test fun coverDetailDark100() = capture("coverDetail_dark_100", WorkoutsScreenshotFixture.detail, dark = true, fontScale = 1f)

    @Test fun coverDetailDark200() = capture("coverDetail_dark_200", WorkoutsScreenshotFixture.detail, dark = true, fontScale = 2f)
}
