package dev.baker272.vitals.feature.settings.home

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings at cover (360 dp) and main (840 dp) widths, light and dark, 100% and 200% font scale. Shows metric units and the
 * lock off. Goldens are recorded by the `Record screenshots` workflow and live in `src/test/snapshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h3000dp-xhdpi")
class SettingsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, widthDp: Int, dark: Boolean, fontScale: Float) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) {
                    Surface(Modifier.width(widthDp.dp).height(SCREEN_HEIGHT_DP.dp), color = MaterialTheme.colorScheme.background) {
                        SettingsContent(
                            state = SettingsUiState(UnitSystem.METRIC, appLockEnabled = false, maxHeartRate = 185),
                            lockAvailable = true,
                            onUnitSystem = {},
                            onAppLock = {},
                            onOpenPrivacy = {},
                            onOpenDiagnostics = {},
                            onConfirmDelete = {}
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/snapshots/settings_$name.png")
    }

    @Test fun coverLight100() = capture("cover_light_100", COVER_WIDTH_DP, dark = false, fontScale = 1f)

    @Test fun coverLight200() = capture("cover_light_200", COVER_WIDTH_DP, dark = false, fontScale = 2f)

    @Test fun coverDark100() = capture("cover_dark_100", COVER_WIDTH_DP, dark = true, fontScale = 1f)

    @Test fun coverDark200() = capture("cover_dark_200", COVER_WIDTH_DP, dark = true, fontScale = 2f)

    @Test fun mainLight100() = capture("main_light_100", MAIN_WIDTH_DP, dark = false, fontScale = 1f)

    @Test fun mainLight200() = capture("main_light_200", MAIN_WIDTH_DP, dark = false, fontScale = 2f)

    @Test fun mainDark100() = capture("main_dark_100", MAIN_WIDTH_DP, dark = true, fontScale = 1f)

    @Test fun mainDark200() = capture("main_dark_200", MAIN_WIDTH_DP, dark = true, fontScale = 2f)

    private companion object {
        const val COVER_WIDTH_DP = 360
        const val MAIN_WIDTH_DP = 840
        const val SCREEN_HEIGHT_DP = 2000
    }
}
