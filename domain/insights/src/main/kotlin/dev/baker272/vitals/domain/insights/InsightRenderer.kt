package dev.baker272.vitals.domain.insights

import dev.baker272.vitals.core.model.MetricId
import java.time.YearMonth

/** Converts typed values to display text. Implemented at the UI edge, where units and locale are known. */
interface InsightFormatter {
    /** The metric's name as it reads mid-sentence, for example "resting heart rate". */
    fun metricName(metric: MetricId): String

    /** A level of [metric] from its internal unit, with its display unit, for example "62 bpm" or "7 h 42 min". */
    fun quantity(metric: MetricId, value: Double): String

    /** A non-negative difference in [metric], for example "2 kg". */
    fun change(metric: MetricId, value: Double): String

    /** A month name, for example "September". */
    fun month(month: YearMonth): String
}

/** Fills a rule's template from an [Insight]. */
object InsightRenderer {
    private val placeholder = Regex("""\{(\w+)\}""")

    /** The sentence for [insight] using [rule]'s template. Fails if the template names a value the insight lacks. */
    fun render(rule: InsightRule, insight: Insight, formatter: InsightFormatter): String {
        require(rule.id == insight.ruleId) { "insight was not produced by this rule" }
        return placeholder.replace(rule.template) { match ->
            val name = match.groupValues[1]
            if (name == "metric") {
                formatter.metricName(insight.metric)
            } else {
                val value = requireNotNull(insight.values[name]) { "missing value for {$name}" }
                format(value, insight.metric, formatter)
            }
        }
    }

    private fun format(value: InsightValue, metric: MetricId, formatter: InsightFormatter): String = when (value) {
        is InsightValue.Quantity -> formatter.quantity(metric, value.value)
        is InsightValue.Change -> formatter.change(metric, value.value)
        is InsightValue.Count -> value.value.toString()
        is InsightValue.Month -> formatter.month(value.value)
        is InsightValue.Side -> if (value.direction == DriftDirection.ABOVE) "above" else "below"
        is InsightValue.Trend -> if (value.up) "up" else "down"
    }
}
