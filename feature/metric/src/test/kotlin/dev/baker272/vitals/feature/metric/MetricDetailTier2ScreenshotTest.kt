package dev.baker272.vitals.feature.metric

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
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.core.testing.settleChart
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
 * Tier 2 metric detail with Tier 2 faked on: Samsung's energy score (no badge, no verdict) and skin temperature (only a
 * difference from the usual). Synthetic data throughout. Goldens are recorded by the `Record screenshots` workflow.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h3000dp-xhdpi")
class MetricDetailTier2ScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = SyntheticDatasets.DEFAULT_END
    private val data = SyntheticDatasets.normal().withTier2Metrics()
    private val window = today.minusDays(59)..today
    private val text = ValueText(UnitSystem.US, Locale.US)

    private fun series(metric: MetricId) = DailySeriesBuilder.build(metric, window, data.measurements)

    private fun readings(metric: MetricId) = data.measurements.filter { it.metric == metric }

    private val energy: MetricUiState = MetricContentBuilder(MetricId.ENERGY_SCORE, today, text, Locale.US)
        .build(MetricRange.WEEK, series(MetricId.ENERGY_SCORE), readings(MetricId.ENERGY_SCORE), "5 min ago")

    private val skin: MetricUiState = MetricContentBuilder(
        MetricId.SKIN_TEMPERATURE,
        today,
        text,
        Locale.US,
        MetricUnit.DEGREES_CELSIUS_DELTA
    )
        .build(
            MetricRange.WEEK,
            requireNotNull(SkinTemperatureDelta.of(series(MetricId.SKIN_TEMPERATURE), today)),
            readings(MetricId.SKIN_TEMPERATURE),
            "5 min ago"
        )

    private fun capture(name: String, state: MetricUiState, widthDp: Int, dark: Boolean, fontScale: Float) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) {
                    Surface(Modifier.width(widthDp.dp).height(SCREEN_HEIGHT_DP.dp), color = MaterialTheme.colorScheme.background) {
                        MetricDetailContent(state, MetricRange.WEEK, onRange = {}, onBack = {})
                    }
                }
            }
        }
        composeRule.settleChart()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/metric_tier2_$name.png")
    }

    @Test fun energyCoverLight100() = capture("energy_cover_light_100", energy, COVER_WIDTH_DP, dark = false, fontScale = 1f)

    @Test fun energyMainDark200() = capture("energy_main_dark_200", energy, MAIN_WIDTH_DP, dark = true, fontScale = 2f)

    @Test fun skinCoverLight100() = capture("skin_cover_light_100", skin, COVER_WIDTH_DP, dark = false, fontScale = 1f)

    @Test fun skinMainDark200() = capture("skin_main_dark_200", skin, MAIN_WIDTH_DP, dark = true, fontScale = 2f)

    private companion object {
        const val COVER_WIDTH_DP = 360
        const val MAIN_WIDTH_DP = 840
        const val SCREEN_HEIGHT_DP = 1400
    }
}
