package dev.baker272.vitals.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The first time a metric card is opened after the process starts, which is what the owner sees hitching. Every iteration
 * kills the process and cold starts the app in setup, then measures only the tap on the card until the detail screen is
 * up, so each sample is a true first open.
 *
 * Run the same card under different compilation modes to separate the causes:
 * - `None` shows the cost with nothing compiled ahead of time.
 * - `BaselineProfile` shows what the shipped profile buys.
 * - `Full` is the best ahead-of-time case. If `Full` still hitches, the cost is not interpreted code: look for first-use work
 *   such as GPU shader compilation, class initialisation or font loading in the Perfetto trace.
 *
 * Read `frameDurationCpuMs` and `frameOverrunMs` at P90 and P99, and the `MetricDetail.build` section, which must not run
 * on the main thread. Use a real device with the `benchmark` build and seeded synthetic data (see `docs/testing.md`).
 */
@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class FirstOpenBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test fun stepsNoCompilation() = firstOpen(STEPS, CompilationMode.None())

    @Test fun stepsBaselineProfile() = firstOpen(STEPS, CompilationMode.Partial(BaselineProfileMode.Require))

    @Test fun stepsFullCompilation() = firstOpen(STEPS, CompilationMode.Full())

    @Test fun heartRateBaselineProfile() = firstOpen(HEART_RATE, CompilationMode.Partial(BaselineProfileMode.Require))

    @Test fun distanceBaselineProfile() = firstOpen(DISTANCE, CompilationMode.Partial(BaselineProfileMode.Require))

    private fun firstOpen(card: String, mode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(
            FrameTimingMetric(),
            TraceSectionMetric(BUILD_SECTION, TraceSectionMetric.Mode.Max)
        ),
        compilationMode = mode,
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
        setupBlock = {
            // A fresh process each time, so classes, fonts and caches are cold again for the card being opened.
            killProcess()
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.text(card)), UI_TIMEOUT_MS)
            scrollToCard(card)
        },
        measureBlock = {
            device.findObject(By.text(card))?.click() ?: error("Card $card not found on Today")
            device.wait(Until.hasObject(By.desc(BACK_DESCRIPTION)), UI_TIMEOUT_MS)
            device.waitForIdle()
        }
    )

    private fun MacrobenchmarkScope.scrollToCard(card: String) {
        val list = device.findObject(By.scrollable(true)) ?: return
        list.setGestureMargin(device.displayWidth / GESTURE_MARGIN_DIVISOR)
        repeat(MAX_SCROLLS) {
            if (device.hasObject(By.text(card))) return
            list.scroll(Direction.DOWN, SCROLL_FRACTION)
            device.waitForIdle()
        }
    }

    private companion object {
        const val TARGET_PACKAGE = "dev.baker272.vitals.benchmark"
        const val STEPS = "Steps"
        const val HEART_RATE = "Heart rate"
        const val DISTANCE = "Distance"
        const val BACK_DESCRIPTION = "Back"
        const val BUILD_SECTION = "MetricDetail.build"
        const val ITERATIONS = 10
        const val MAX_SCROLLS = 6
        const val SCROLL_FRACTION = 0.6f
        const val GESTURE_MARGIN_DIVISOR = 5
        const val UI_TIMEOUT_MS = 5_000L
    }
}
