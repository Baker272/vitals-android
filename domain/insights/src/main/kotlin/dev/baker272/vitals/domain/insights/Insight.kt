package dev.baker272.vitals.domain.insights

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.MetricDescriptor
import dev.baker272.vitals.core.model.MetricId
import java.time.LocalDate
import java.time.YearMonth

/** One metric's data as the rules see it. */
data class MetricInput(val descriptor: MetricDescriptor, val series: DailySeries) {
    init {
        require(descriptor.id == series.metric) { "series and descriptor must be for the same metric" }
    }
}

/** A typed value behind a sentence. Values stay in internal units; [InsightFormatter] converts them at the UI edge. */
sealed interface InsightValue {
    /** A level of the metric, in its internal unit. */
    data class Quantity(val value: Double) : InsightValue

    /** A non-negative difference in the metric, in its internal unit. */
    data class Change(val value: Double) : InsightValue

    /** A whole number of days or readings. */
    data class Count(val value: Int) : InsightValue

    /** A calendar month. */
    data class Month(val value: YearMonth) : InsightValue

    /** Which side of the usual range. Rendered as "above" or "below". */
    data class Side(val direction: DriftDirection) : InsightValue

    /** Which way a level moved. Rendered as "up" or "down". */
    data class Trend(val up: Boolean) : InsightValue
}

/**
 * One sentence of a summary, kept as data so the "?" bubble can show exactly where it came from.
 *
 * @property ruleId the [InsightRule.id] that produced it.
 * @property values the template's arguments, keyed by placeholder name. These are also the numbers shown in the "?" bubble.
 * @property baselines every baseline the rule read, so each number traces back to its window and sample size.
 */
data class Insight(val ruleId: String, val metric: MetricId, val values: Map<String, InsightValue>, val baselines: List<Baseline>)

/**
 * A deterministic rule that may produce one [Insight] for one metric and one week.
 *
 * Rules describe, never diagnose: no cause, condition or treatment, and no judgement of a direction as good or bad.
 * Every [template] is reviewed by W8 before it ships.
 */
interface InsightRule {
    /** Stable identifier, shown in the "?" bubble. Never reuse an id for a different meaning. */
    val id: String

    /**
     * Plain-language English sentence. `{metric}` is the metric name; every other `{name}` is a key of [Insight.values].
     */
    val template: String

    /** Fewest readings in the period the rule looks at before it may say anything. Baseline minimums apply on top. */
    val minimumSamples: Int

    /** The insight for [input] in the week ending on [weekEnd], or null when the rule has nothing to say. */
    fun evaluate(input: MetricInput, weekEnd: LocalDate): Insight?
}

/** A week's insights, in the order the rules were given. */
data class WeeklySummary(val weekStart: LocalDate, val weekEnd: LocalDate, val insights: List<Insight>)

/** Builds weekly summaries from a fixed list of rules. */
class WeeklySummaryBuilder(private val rules: List<InsightRule> = InsightRules.ALL) {
    init {
        require(rules.map { it.id }.toSet().size == rules.size) { "rule ids must be unique" }
    }

    /** Runs every rule over every metric for the seven local days ending on [weekEnd]. Rule order wins over metric order. */
    fun build(inputs: List<MetricInput>, weekEnd: LocalDate): WeeklySummary = WeeklySummary(
        weekStart = weekEnd.minusDays(DAYS_IN_WEEK - 1L),
        weekEnd = weekEnd,
        insights = rules.flatMap { rule -> inputs.mapNotNull { rule.evaluate(it, weekEnd) } }
    )

    /** Week length constants. */
    companion object {
        /** Days in a summary week. */
        const val DAYS_IN_WEEK = 7
    }
}
