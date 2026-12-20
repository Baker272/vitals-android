package dev.baker272.vitals.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Traces the Steps metric detail back to Today transition, to find the cause of the late Today pop-in seen after a
 * predictive back gesture. Measurements only, so the cause can be confirmed before anything is fixed.
 *
 * Two journeys, each measured from the moment back is triggered until Today is drawn:
 * - [backPress] commits back immediately, which isolates the cost of showing Today again.
 * - [predictiveBackSwipe] drags slowly from the screen edge and releases, which runs the predictive back animation
 *   while Today is composed underneath, the case the owner's video showed.
 *
 * Read `frameDurationCpuMs` and `frameOverrunMs` at P90 and P99 for jank, and the two recompose metrics for how much
 * composition happens during the transition. Every iteration also writes a Perfetto trace; open the slowest in the
 * Perfetto UI and look at the main thread and at `Choreographer#doFrame` slices around the back event for the long
 * frame. If the app adds `trace("...")` sections around the Today ViewModel subscription or the count-up and pop-in
 * animations, add a [TraceSectionMetric] for each here to see them directly. Run on a real device with the `benchmark`
 * build and seeded synthetic data (see `docs/testing.md`).
 */
@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class BackTransitionBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun backPress() = measure { device.pressBack() }

    @Test
    fun predictiveBackSwipe() = measure {
        val y = device.displayHeight / 2
        val edgeX = EDGE_START_PX
        // A slow drag from the left edge keeps the predictive back animation on screen before the release commits it.
        device.swipe(edgeX, y, device.displayWidth / SWIPE_DISTANCE_DIVISOR, y, SWIPE_STEPS)
    }

    private fun measure(block: MacrobenchmarkScope.() -> Unit) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(
            FrameTimingMetric(),
            TraceSectionMetric(RECOMPOSE_SECTION, TraceSectionMetric.Mode.Sum),
            TraceSectionMetric(RECOMPOSE_SECTION, TraceSectionMetric.Mode.Max)
        ),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            openStepsDetail()
        },
        measureBlock = {
            block()
            // Today is back when its Steps card is on screen again; waiting for it keeps the whole transition in the trace.
            device.wait(Until.hasObject(By.text(STEPS_CARD_TITLE)), UI_TIMEOUT_MS)
        }
    )

    private fun MacrobenchmarkScope.openStepsDetail() {
        val card = device.wait(Until.findObject(By.text(STEPS_CARD_TITLE)), UI_TIMEOUT_MS) ?: error("Steps card not found")
        card.click()
        device.wait(Until.hasObject(By.descContains(CHART_SUMMARY_MARKER)), UI_TIMEOUT_MS)
    }

    private companion object {
        const val TARGET_PACKAGE = "dev.baker272.vitals.benchmark"
        const val STEPS_CARD_TITLE = "Steps"
        const val CHART_SUMMARY_MARKER = ", last "
        const val RECOMPOSE_SECTION = "Recomposer:recompose"
        const val ITERATIONS = 15
        const val EDGE_START_PX = 2
        const val SWIPE_DISTANCE_DIVISOR = 2
        const val SWIPE_STEPS = 90
        const val UI_TIMEOUT_MS = 5_000L
    }
}
