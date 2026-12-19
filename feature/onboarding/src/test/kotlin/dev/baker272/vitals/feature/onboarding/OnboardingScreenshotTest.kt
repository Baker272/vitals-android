package dev.baker272.vitals.feature.onboarding

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Onboarding screens at cover (360 dp) and main (840 dp) widths. The welcome screen runs the full matrix: light and dark,
 * 100% and 200% font scale. The update and unavailable screens are captured light at 100% and dark at 200%.
 * Goldens are recorded by the `Record screenshots` workflow and live in `src/test/snapshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h3000dp-xhdpi")
class OnboardingScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(name: String, state: OnboardingUiState, widthDp: Int, dark: Boolean, fontScale: Float) {
        val heightDp = if (fontScale > 1f) TALL_DP else SHORT_DP
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) {
                    OnboardingScreen(state, {}, {}, {}, {}, Modifier.size(widthDp.dp, heightDp.dp))
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/snapshots/onboarding_$name.png")
    }

    @Test fun welcomeCoverLight100() = capture("welcome_cover_light_100", OnboardingUiState.Welcome, COVER_DP, dark = false, fontScale = 1f)

    @Test fun welcomeCoverLight200() = capture("welcome_cover_light_200", OnboardingUiState.Welcome, COVER_DP, dark = false, fontScale = 2f)

    @Test fun welcomeCoverDark100() = capture("welcome_cover_dark_100", OnboardingUiState.Welcome, COVER_DP, dark = true, fontScale = 1f)

    @Test fun welcomeCoverDark200() = capture("welcome_cover_dark_200", OnboardingUiState.Welcome, COVER_DP, dark = true, fontScale = 2f)

    @Test fun welcomeMainLight100() = capture("welcome_main_light_100", OnboardingUiState.Welcome, MAIN_DP, dark = false, fontScale = 1f)

    @Test fun welcomeMainLight200() = capture("welcome_main_light_200", OnboardingUiState.Welcome, MAIN_DP, dark = false, fontScale = 2f)

    @Test fun welcomeMainDark100() = capture("welcome_main_dark_100", OnboardingUiState.Welcome, MAIN_DP, dark = true, fontScale = 1f)

    @Test fun welcomeMainDark200() = capture("welcome_main_dark_200", OnboardingUiState.Welcome, MAIN_DP, dark = true, fontScale = 2f)

    @Test fun updateCoverLight100() = capture(
        "update_cover_light_100",
        OnboardingUiState.UpdateRequired,
        COVER_DP,
        dark = false,
        fontScale = 1f
    )

    @Test fun updateMainDark200() = capture("update_main_dark_200", OnboardingUiState.UpdateRequired, MAIN_DP, dark = true, fontScale = 2f)

    @Test fun unavailableCoverLight100() =
        capture("unavailable_cover_light_100", OnboardingUiState.Unavailable, COVER_DP, dark = false, fontScale = 1f)

    @Test fun unavailableMainDark200() = capture(
        "unavailable_main_dark_200",
        OnboardingUiState.Unavailable,
        MAIN_DP,
        dark = true,
        fontScale = 2f
    )

    private companion object {
        const val COVER_DP = 360
        const val MAIN_DP = 840
        const val SHORT_DP = 780
        const val TALL_DP = 1500
    }
}
