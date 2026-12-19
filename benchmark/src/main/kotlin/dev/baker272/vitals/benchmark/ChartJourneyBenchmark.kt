package dev.baker272.vitals.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame timing for the two journeys that matter at 120 Hz: scrolling Today, and scrubbing the chart on a metric detail
 * screen. Measurements only. Run on a real device with the `benchmark` build and seeded synthetic data (see
 * `docs/testing.md`), because the emulator gives misleading numbers. The report to read is `frameDurationCpuMs` at P50,
 * P90 and P99, and `frameOverrunMs`.
 *
 * Screens are found by their visible text and content descriptions, so no test tags are needed in the app.
 */
@RunWith(AndroidJUnit4::class)
class ChartJourneyBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun todayScroll() = measure {
        val device = device
        val list = device.wait(Until.findObject(By.scrollable(true)), UI_TIMEOUT_MS) ?: error("Today list not found")
        list.setGestureMargin(device.displayWidth / GESTURE_MARGIN_DIVISOR)
        repeat(SCROLL_PASSES) {
            list.fling(Direction.DOWN)
            device.waitForIdle()
            list.fling(Direction.UP)
            device.waitForIdle()
        }
    }

    @Test
    fun metricChartScrub() = measure(setup = { openStepsDetail(device) }) {
        val device = device
        val chart = device.wait(Until.findObject(By.descContains(CHART_SUMMARY_MARKER)), UI_TIMEOUT_MS)
            ?: error("Chart not found on the metric detail screen")
        val bounds = chart.visibleBounds
        val y = bounds.centerY()
        repeat(SCRUB_PASSES) {
            device.swipe(bounds.left + EDGE_PX, y, bounds.right - EDGE_PX, y, SCRUB_STEPS)
            device.swipe(bounds.right - EDGE_PX, y, bounds.left + EDGE_PX, y, SCRUB_STEPS)
        }
    }

    private fun measure(
        setup: androidx.benchmark.macro.MacrobenchmarkScope.() -> Unit = {},
        block: androidx.benchmark.macro.MacrobenchmarkScope.() -> Unit
    ) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.text(STEPS_CARD_TITLE)), UI_TIMEOUT_MS)
            setup()
        },
        measureBlock = block
    )

    private fun openStepsDetail(device: UiDevice) {
        val card = device.wait(Until.findObject(By.text(STEPS_CARD_TITLE)), UI_TIMEOUT_MS) ?: error("Steps card not found")
        card.click()
        device.wait(Until.hasObject(By.descContains(CHART_SUMMARY_MARKER)), UI_TIMEOUT_MS)
    }

    private companion object {
        const val TARGET_PACKAGE = "dev.baker272.vitals.benchmark"
        const val STEPS_CARD_TITLE = "Steps"

        /** Every chart summary contains "last N days", which is how the chart is found without a test tag. */
        const val CHART_SUMMARY_MARKER = ", last "
        const val ITERATIONS = 10
        const val SCROLL_PASSES = 3
        const val SCRUB_PASSES = 3
        const val SCRUB_STEPS = 60
        const val EDGE_PX = 24
        const val GESTURE_MARGIN_DIVISOR = 5
        const val UI_TIMEOUT_MS = 5_000L
    }
}
