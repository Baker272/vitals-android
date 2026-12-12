package dev.baker272.vitals.domain.insights

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.MetricId
import java.time.YearMonth
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class InsightTemplatesTest {
    /** Plain formatter for tests: one decimal place and a fake unit. */
    private val formatter =
        object : InsightFormatter {
            override fun metricName(metric: MetricId) = metric.key.replace('_', ' ')

            override fun quantity(metric: MetricId, value: Double) = String.format(Locale.ROOT, "%.1f u", value)

            override fun change(metric: MetricId, value: Double) = String.format(Locale.ROOT, "%.1f u", value)

            override fun month(month: YearMonth) = month.month.name.lowercase().replaceFirstChar(Char::uppercase)
        }

    private val metric = MetricId.WEIGHT

    private fun render(rule: InsightRule, values: Map<String, InsightValue>) =
        InsightRenderer.render(rule, Insight(rule.id, metric, values, emptyList()), formatter)

    @Test
    fun `every template renders as reviewed`() {
        assertThat(
            render(InsightRules.DriftDays, mapOf("side" to InsightValue.Side(DriftDirection.ABOVE), "days" to InsightValue.Count(5)))
        ).isEqualTo("Your weight has been above your usual range for 5 days.")
        assertThat(
            render(
                InsightRules.DriftReadings,
                mapOf("side" to InsightValue.Side(DriftDirection.BELOW), "readings" to InsightValue.Count(2))
            )
        ).isEqualTo("Your last 2 weight readings have been below your usual range.")
        assertThat(
            render(
                InsightRules.LongTermChange,
                mapOf(
                    "trend" to InsightValue.Trend(up = true),
                    "change" to InsightValue.Change(2.0),
                    "month" to InsightValue.Month(YearMonth.of(2030, 9))
                )
            )
        ).isEqualTo("Your usual weight has moved up about 2.0 u since September.")
        assertThat(
            render(
                InsightRules.LongTermChange,
                mapOf(
                    "trend" to InsightValue.Trend(up = false),
                    "change" to InsightValue.Change(1.0),
                    "month" to InsightValue.Month(YearMonth.of(2030, 1))
                )
            )
        )
            .isEqualTo("Your usual weight has moved down about 1.0 u since January.")
        val week =
            mapOf(
                "average" to InsightValue.Quantity(105.0),
                "days" to InsightValue.Count(6),
                "low" to InsightValue.Quantity(100.0),
                "high" to InsightValue.Quantity(110.0)
            )
        assertThat(render(InsightRules.WeekDailyTotal, week))
            .isEqualTo("This week your weight averaged 105.0 u a day, over 6 days with data. Your usual range is 100.0 u to 110.0 u.")
        assertThat(render(InsightRules.WeekAverage, week))
            .isEqualTo("This week your weight averaged 105.0 u, over 6 days with data. Your usual range is 100.0 u to 110.0 u.")
    }

    @Test
    fun `rendering checks the rule and its values`() {
        assertThrows(IllegalArgumentException::class.java) {
            InsightRenderer.render(InsightRules.DriftDays, Insight("other", metric, emptyMap(), emptyList()), formatter)
        }
        assertThrows(IllegalArgumentException::class.java) { render(InsightRules.DriftDays, emptyMap()) }
    }

    @Test
    fun `templates stay calm, factual and free of diagnosis`() {
        // AGENTS.md section 10: describe, never diagnose. W8 reviews every template; this list catches regressions.
        val banned =
            listOf(
                "—", "!", "should", "must", "risk", "danger", "warning", "alarm", "concern", "worry", "healthy", "unhealthy",
                "good", "bad", "better", "worse", "normal", "abnormal", "disease", "illness", "sick", "condition", "symptom",
                "diagnos", "treat", "doctor", "because", "due to", "caused", "streak", "goal", "fail", "great", "poor"
            )
        InsightRules.ALL.forEach { rule ->
            val text = rule.template.lowercase()
            banned.forEach { word -> assertThat(text).doesNotContain(word) }
            assertThat(rule.template).startsWith(rule.template.take(1).uppercase())
            assertThat(rule.template).endsWith(".")
        }
    }

    @Test
    fun `rule ids are stable`() {
        assertThat(InsightRules.ALL.map { it.id })
            .containsExactly("drift-days", "drift-readings", "long-term-change", "week-daily-total", "week-average").inOrder()
    }
}
