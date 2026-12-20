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
import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.ChartPoint
import dev.baker272.vitals.core.charts.UsualRange
import dev.baker272.vitals.core.common.DisplayValue
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.WorkoutCategory
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Today at cover (360 dp) and main (840 dp) widths, light and dark, 100% and 200% font scale, with synthetic values.
 * Goldens are recorded by the `Record screenshots` workflow and live in `src/test/snapshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h3000dp-xhdpi")
class TodayScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun value(number: String, unit: String = "") = DisplayValue(number, unit, "$number $unit".trim())

    private fun trend(range: UsualRange?, vararg values: Double?) = ChartData(
        values.mapIndexed { i, v -> ChartPoint(LocalDate.of(2030, 1, 1 + i), v) },
        range
    )

    private val state = TodayUiState(
        dateText = "Tue 8 Dec",
        updatedText = "Updated 5 min ago",
        syncFailed = false,
        cards = listOf(
            TodayCard(
                TodayCardId.STEPS,
                CardContent.Value(value("8,000"), CardDetail.SoFarToday),
                DriftInfo(DriftKind.STEADY, "7,000 to 9,000", 28),
                trend = trend(UsualRange(7000.0, 9000.0), 8200.0, 7600.0, 8800.0, 7900.0, 8400.0, 7300.0, 8000.0),
                target = OpenTarget.Metric(MetricId.STEPS)
            ),
            TodayCard(
                TodayCardId.DISTANCE,
                CardContent.Value(value("3.50", "mi"), CardDetail.SoFarToday),
                DriftInfo(DriftKind.ABOVE, "2.80 to 3.20 mi", 28),
                trend = trend(UsualRange(2.8, 3.2), 3.0, 3.1, null, 3.4, 3.5, null, 3.6),
                target = OpenTarget.Metric(MetricId.DISTANCE)
            ),
            TodayCard(
                TodayCardId.ACTIVE_MINUTES,
                CardContent.Value(value("45 min"), CardDetail.AcrossWorkouts(2)),
                target = OpenTarget.Workouts
            ),
            TodayCard(
                TodayCardId.HEART_RATE,
                CardContent.Value(value("70", "bpm"), CardDetail.HeartRateRange("2:05 pm", "60", "100")),
                source = "Samsung Health, recorded automatically",
                target = OpenTarget.Metric(MetricId.HEART_RATE)
            ),
            TodayCard(TodayCardId.BLOOD_OXYGEN, CardContent.PermissionMissing, target = OpenTarget.Metric(MetricId.OXYGEN_SATURATION)),
            TodayCard(
                TodayCardId.SLEEP,
                CardContent.Value(value("7 h 30 min"), CardDetail.WokeAt("6:30 am")),
                DriftInfo(DriftKind.LEARNING, null, 28),
                trend = trend(null, 7.0, 7.4, 6.8, 7.5, null, 7.2, 7.5),
                target = OpenTarget.Sleep
            ),
            TodayCard(TodayCardId.WEIGHT, CardContent.NoData, target = OpenTarget.Metric(MetricId.WEIGHT)),
            TodayCard(
                TodayCardId.WORKOUTS,
                CardContent.Workouts(
                    listOf(
                        WorkoutLine(WorkoutCategory.RUNNING, null, "30 min", "6:00 pm"),
                        WorkoutLine(WorkoutCategory.WALKING, null, "15 min", "8:00 am")
                    )
                ),
                target = OpenTarget.Workouts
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
        composeRule.onRoot().captureRoboImage("src/test/snapshots/today_$name.png")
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
        const val SCREEN_HEIGHT_DP = 1600
    }
}
