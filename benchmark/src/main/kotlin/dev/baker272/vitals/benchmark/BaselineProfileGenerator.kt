package dev.baker272.vitals.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records a baseline profile by walking the journeys the owner uses: Today, a metric detail with a range switch,
 * Sleep, Workouts, and back. Run on a real device with the `benchmark` build and seeded synthetic data. The profile
 * is written on the device, and the steps to pull it into `app/src/main/baseline-prof.txt` are in `docs/testing.md`.
 *
 * Screens are found by their visible text, so no test tags are needed in the app.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = TARGET_PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text(STEPS_CARD_TITLE)), UI_TIMEOUT_MS)

        scrollToday()
        openAndLeaveStepsDetail()
        visitTab(TAB_SLEEP)
        visitTab(TAB_WORKOUTS)
        visitTab(TAB_INSIGHTS)
        visitTab(TAB_SETTINGS)
        visitTab(TAB_TODAY)
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.scrollToday() {
        val list = device.findObject(By.scrollable(true)) ?: return
        list.setGestureMargin(device.displayWidth / GESTURE_MARGIN_DIVISOR)
        list.fling(Direction.DOWN)
        device.waitForIdle()
        list.fling(Direction.UP)
        device.waitForIdle()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.openAndLeaveStepsDetail() {
        device.findObject(By.text(STEPS_CARD_TITLE))?.click() ?: return
        device.wait(Until.hasObject(By.descContains(CHART_SUMMARY_MARKER)), UI_TIMEOUT_MS)
        for (range in listOf(RANGE_WEEK, RANGE_MONTH, RANGE_DAY)) {
            device.findObject(By.text(range))?.click()
            device.waitForIdle()
        }
        device.pressBack()
        device.wait(Until.hasObject(By.text(STEPS_CARD_TITLE)), UI_TIMEOUT_MS)
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.visitTab(label: String) {
        device.findObject(By.text(label))?.click() ?: return
        device.waitForIdle()
        device.findObject(By.scrollable(true))?.let {
            it.setGestureMargin(device.displayWidth / GESTURE_MARGIN_DIVISOR)
            it.fling(Direction.DOWN)
            device.waitForIdle()
        }
    }

    private companion object {
        const val TARGET_PACKAGE = "dev.baker272.vitals.benchmark"
        const val STEPS_CARD_TITLE = "Steps"
        const val CHART_SUMMARY_MARKER = ", last "
        const val RANGE_DAY = "Day"
        const val RANGE_WEEK = "Week"
        const val RANGE_MONTH = "Month"
        const val TAB_TODAY = "Today"
        const val TAB_SLEEP = "Sleep"
        const val TAB_WORKOUTS = "Workouts"
        const val TAB_INSIGHTS = "Insights"
        const val TAB_SETTINGS = "Settings"
        const val GESTURE_MARGIN_DIVISOR = 5
        const val UI_TIMEOUT_MS = 5_000L
    }
}
