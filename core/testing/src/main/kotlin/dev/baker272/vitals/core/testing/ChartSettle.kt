package dev.baker272.vitals.core.testing

import androidx.compose.ui.test.junit4.ComposeTestRule

private const val CHART_SETTLE_MILLIS = 1_000L
private const val SETTLE_ROUNDS = 3
private const val SETTLE_REAL_TIME_MILLIS = 300L

/**
 * Lets a Vico chart finish before a screenshot is taken.
 *
 * The chart feeds its model from a background coroutine that the Compose test clock does not control, and then animates
 * in. Waiting on the test clock alone raced it, which showed up as a rare one-off golden diff in CI. This gives the
 * background work real time, then steps the test clock, a few times over.
 */
fun ComposeTestRule.settleChart() {
    repeat(SETTLE_ROUNDS) {
        Thread.sleep(SETTLE_REAL_TIME_MILLIS)
        waitForIdle()
        mainClock.advanceTimeBy(CHART_SETTLE_MILLIS)
    }
}
