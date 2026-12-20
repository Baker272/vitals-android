package dev.baker272.vitals.core.charts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.testing.settleChart
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Regression for the 0.1.0 crash: on metric detail, switching Week to Month worked but Month back to Week crashed the app.
 * The chart is fed a wider data set, left scrolled to its newest end, and then handed a narrower one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RangeSwitchTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val steps = MetricCatalog.all.first { it.id == MetricId.STEPS }
    private val weight = MetricCatalog.all.first { it.id == MetricId.WEIGHT }
    private val format: (Double) -> String = { "%,.0f".format(Locale.US, it) }

    @Test fun barsMonthToWeek() = switchDown(steps) { days -> ChartFixtures.wave(days, 8000.0, 2500.0, UsualRange(5500.0, 10500.0)) }

    @Test fun linesMonthToWeek() = switchDown(weight) { days -> ChartFixtures.wave(days, 70.0, 6.0, UsualRange(66.0, 74.0)) }

    @Test fun barsMonthToWeekWithoutBand() = switchDown(steps) { days -> ChartFixtures.wave(days, 8000.0, 2500.0, null) }

    @Test fun monthToWeekWithGaps() = switchDown(weight) { days ->
        ChartFixtures.wave(days, 70.0, 6.0, UsualRange(66.0, 74.0)) { it % 3 == 0 }
    }

    @Test fun weekToMonthToWeekToMonth() {
        var days by mutableStateOf(7)
        show(weight) { ChartFixtures.wave(days, 70.0, 6.0, UsualRange(66.0, 74.0)) }
        traced {
            repeat(2) {
                days = 30
                composeRule.settleChart()
                days = 7
                composeRule.settleChart()
            }
        }
    }

    /**
     * CI prints a failure as its class plus the first frame in the test class, with no message. This puts the root cause's
     * message and top frames into that frame's file name, so the log shows what actually went wrong.
     */
    private fun traced(block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            var root: Throwable = t
            while (root.cause != null && root.cause !== root) root = checkNotNull(root.cause)
            val frames = root.stackTrace.take(TRACE_FRAMES).joinToString(" | ") {
                "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
            }
            val text = "${root.javaClass.simpleName}: ${root.message} || $frames".replace('\n', ' ')
            val report = AssertionError(text, t)
            report.stackTrace = arrayOf(StackTraceElement(RangeSwitchTest::class.java.name, "traced", text, 1))
            throw report
        }
    }

    private fun switchDown(descriptor: dev.baker272.vitals.core.model.MetricDescriptor, data: (Int) -> ChartData) = traced {
        var days by mutableStateOf(30)
        composeRule.setContent {
            VitalsTheme { MetricChart(descriptor, data(days), format, locale = Locale.US) }
        }
        composeRule.settleChart()
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.settleChart()
        days = 7
        composeRule.settleChart()
    }

    private fun show(descriptor: dev.baker272.vitals.core.model.MetricDescriptor, data: () -> ChartData) {
        composeRule.setContent { VitalsTheme { MetricChart(descriptor, data(), format, locale = Locale.US) } }
        composeRule.settleChart()
    }

    private companion object {
        const val TRACE_FRAMES = 12
    }
}
