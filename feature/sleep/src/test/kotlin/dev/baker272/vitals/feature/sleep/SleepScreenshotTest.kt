package dev.baker272.vitals.feature.sleep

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
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.data.repository.DailySeriesBuilder
import java.time.Duration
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
 * Sleep (last night, week trend) at cover (360 dp) and main (840 dp) widths, light and dark, 100% and 200% font scale,
 * with a synthetic series. Goldens are recorded by the `Record screenshots` workflow and live in `src/test/snapshots`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h3000dp-xhdpi")
class SleepScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2030, 1, 31)
    private val offset = ZoneOffset.UTC

    private fun night(index: Int): SleepSession {
        val end = today.minusDays((39 - index).toLong()).atTime(7, 0).toInstant(offset)
        val start = end.minus(Duration.ofHours(8))
        val extra = Duration.ofMinutes((index % 5) * 15L)
        fun at(i: java.time.Instant) = RecordTime(i, offset)
        val stages = listOf(
            SleepStage(SleepStageType.LIGHT, at(start), at(start.plus(Duration.ofHours(3)))),
            SleepStage(SleepStageType.DEEP, at(start.plus(Duration.ofHours(3))), at(start.plus(Duration.ofHours(4)).plus(extra))),
            SleepStage(SleepStageType.REM, at(start.plus(Duration.ofHours(4)).plus(extra)), at(start.plus(Duration.ofHours(6)))),
            SleepStage(SleepStageType.AWAKE, at(start.plus(Duration.ofHours(6))), at(start.plus(Duration.ofMinutes(375)))),
            SleepStage(SleepStageType.LIGHT, at(start.plus(Duration.ofMinutes(375))), at(end))
        )
        return SleepSession("night-$index", at(start), at(end), stages, DataOrigin("com.example.synthetic.app"))
    }

    private val state: SleepUiState = run {
        val sessions = List(40, ::night)
        SleepContentBuilder(today, ValueText(UnitSystem.US, Locale.US), Locale.US).build(
            sessions,
            DailySeriesBuilder.buildSleep(today.minusDays(59)..today, sessions),
            null,
            SleepRange.WEEK,
            "5 min ago"
        )
    }

    private fun capture(name: String, widthDp: Int, dark: Boolean, fontScale: Float) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VitalsTheme(darkTheme = dark) {
                    Surface(Modifier.width(widthDp.dp).height(SCREEN_HEIGHT_DP.dp), color = MaterialTheme.colorScheme.background) {
                        SleepContentView(state, onNight = {}, onRange = {})
                    }
                }
            }
        }
        // The trend chart feeds its model in a coroutine and animates in, so let it settle before the image is taken.
        settleChart()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/sleep_$name.png")
    }

    /**
     * The chart feeds its model from a background coroutine that the Compose test clock does not control, and then animates
     * in. Waiting on the test clock alone raced it, which showed up as a rare one-off golden diff in CI. Give the background
     * work real time, then step the test clock, a few times over, before the image is taken.
     */
    private fun settleChart() {
        repeat(SETTLE_ROUNDS) {
            Thread.sleep(SETTLE_REAL_TIME_MILLIS)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(CHART_SETTLE_MILLIS)
        }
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
        const val CHART_SETTLE_MILLIS = 1_000L
        const val SETTLE_ROUNDS = 3
        const val SETTLE_REAL_TIME_MILLIS = 300L
    }
}
