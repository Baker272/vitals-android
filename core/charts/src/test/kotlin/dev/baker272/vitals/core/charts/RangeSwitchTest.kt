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
 * The chart is fed a wider data set, left scrolled to its newest end, and then handed a narrower one. The bottom axis
 * formatter used to look dates up in the new data while Vico still drew the old, wider model, and returned a blank label,
 * which Vico rejects with an IllegalStateException.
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
        repeat(2) {
            days = 30
            composeRule.settleChart()
            days = 7
            composeRule.settleChart()
        }
    }

    private fun switchDown(descriptor: dev.baker272.vitals.core.model.MetricDescriptor, data: (Int) -> ChartData) {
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
}
