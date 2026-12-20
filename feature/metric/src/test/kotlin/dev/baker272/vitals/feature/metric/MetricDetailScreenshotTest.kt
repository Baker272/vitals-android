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
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import dev.baker272.vitals.core.testing.settleChart
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Metric detail (steps, week view) at cover (360 dp) and main (840 dp) widths, light and dark, 100% and 200% font scale,
 * with a synthetic series. Goldens are recorded by the `Record screenshots` workflow and live in `src/test/snapshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h3000dp-xhdpi")
class MetricDetailScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2030, 1, 31)

    private val state: MetricUiState = MetricContentBuilder(MetricId.STEPS, today, ValueText(UnitSystem.US, Locale.US), Locale.US).build(
        MetricRange.WEEK,
        DailySeries(
            MetricId.STEPS,
            List(60) { i ->
                val date = today.minusDays((59 - i).toLong())
                if (i == 55) DailyValue.Missing(date) else DailyValue.Present(date, 8000.0 + (i % 5) * 400, sampleCount = 1)
            }
        ),
        emptyList(),
        "5 min ago"
    )

    private val dayReadings = listOf(8 to 2400.0, 10 to 1800.0, 14 to 3300.0, 16 to 900.0, 19 to 1100.0).map { (hour, steps) ->
        val time = RecordTime(Instant.parse("2030-01-31T%02d:15:00Z".format(hour)), ZoneOffset.UTC)
        Measurement("synthetic-$hour", MetricId.STEPS, time, time, steps, DataOrigin("synthetic.writer", RecordingMethod.UNKNOWN))
    }

    private val dayState: MetricUiState = MetricContentBuilder(MetricId.STEPS, today, ValueText(UnitSystem.US, Locale.US), Locale.US).build(
        MetricRange.DAY,
        DailySeries(
            MetricId.STEPS,
            List(60) { i ->
                DailyValue.Present(today.minusDays((59 - i).toLong()), 8000.0 + (i % 5) * 400, sampleCount = 1)
            }
        ),
        dayReadings,
        "5 min ago"
    )

    private fun capture(name: String, widthDp: Int, dark: Boolean, fontScale: Float, day: Boolean = false) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) {
                    Surface(Modifier.width(widthDp.dp).height(SCREEN_HEIGHT_DP.dp), color = MaterialTheme.colorScheme.background) {
                        MetricDetailContent(if (day) dayState else state, if (day) MetricRange.DAY else MetricRange.WEEK, onRange = {
                        }, onBack = {})
                    }
                }
            }
        }
        composeRule.settleChart()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/metric_$name.png")
    }

    @Test fun dayCoverLight100() = capture("day_cover_light_100", COVER_WIDTH_DP, dark = false, fontScale = 1f, day = true)

    @Test fun dayCoverDark200() = capture("day_cover_dark_200", COVER_WIDTH_DP, dark = true, fontScale = 2f, day = true)

    @Test fun dayMainLight100() = capture("day_main_light_100", MAIN_WIDTH_DP, dark = false, fontScale = 1f, day = true)

    @Test fun dayMainDark100() = capture("day_main_dark_100", MAIN_WIDTH_DP, dark = true, fontScale = 1f, day = true)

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
        const val SCREEN_HEIGHT_DP = 1400
    }
}
