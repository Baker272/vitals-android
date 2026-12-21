package dev.baker272.vitals.feature.today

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
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.testing.SYNTHETIC_SAMSUNG_HEALTH
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.core.testing.withTier2Metrics
import dev.baker272.vitals.data.repository.DailySeriesBuilder
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The five Tier 2 cards built from the synthetic Tier 2 overlay, through the real card factory, with Tier 2 faked on.
 * Goldens are recorded by the `Record screenshots` workflow.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h3000dp-xhdpi")
class TodayTier2ScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = SyntheticDatasets.DEFAULT_END
    private val window = today.minusDays(59)..today
    private val data = SyntheticDatasets.normal().withTier2Metrics()
    private val cards = TodayCards(today, ValueText(UnitSystem.US, Locale.US), Locale.US)

    private fun series(metric: MetricId) = DailySeriesBuilder.build(metric, window, data.measurements)

    private val state = TodayUiState(
        dateText = "Thu 31 Jan",
        updatedText = "Updated 5 min ago",
        syncFailed = false,
        cards = listOf(
            cards.spot(MetricId.ENERGY_SCORE, series(MetricId.ENERGY_SCORE), SYNTHETIC_SAMSUNG_HEALTH, null, showDrift = false),
            cards.spot(MetricId.SLEEP_SCORE, series(MetricId.SLEEP_SCORE), SYNTHETIC_SAMSUNG_HEALTH, null, showDrift = false),
            cards.skinTemperature(series(MetricId.SKIN_TEMPERATURE), SYNTHETIC_SAMSUNG_HEALTH, null),
            cards.total(
                TodayCardId.ACTIVE_TIME,
                MetricId.ACTIVE_TIME,
                series(MetricId.ACTIVE_TIME),
                null,
                OriginText.describe(SYNTHETIC_SAMSUNG_HEALTH)
            ),
            cards.total(
                TodayCardId.FLOORS_CLIMBED,
                MetricId.FLOORS_CLIMBED,
                series(MetricId.FLOORS_CLIMBED),
                null,
                OriginText.describe(SYNTHETIC_SAMSUNG_HEALTH)
            )
        )
    )

    private fun capture(name: String, widthDp: Int, dark: Boolean, fontScale: Float) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) {
                    Surface(Modifier.width(widthDp.dp).height(SCREEN_HEIGHT_DP.dp), color = MaterialTheme.colorScheme.background) {
                        TodayContent(state, onOpenMetric = {}, onOpenSleep = {}, onOpenWorkouts = {})
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/snapshots/today_tier2_$name.png")
    }

    @Test fun coverLight100() = capture("cover_light_100", COVER_WIDTH_DP, dark = false, fontScale = 1f)

    @Test fun coverDark200() = capture("cover_dark_200", COVER_WIDTH_DP, dark = true, fontScale = 2f)

    @Test fun mainLight100() = capture("main_light_100", MAIN_WIDTH_DP, dark = false, fontScale = 1f)

    @Test fun mainDark100() = capture("main_dark_100", MAIN_WIDTH_DP, dark = true, fontScale = 1f)

    private companion object {
        const val COVER_WIDTH_DP = 360
        const val MAIN_WIDTH_DP = 840
        const val SCREEN_HEIGHT_DP = 1600
    }
}
