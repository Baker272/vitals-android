package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import java.time.LocalDate

/**
 * Rolls readings up into one [DailyValue] per local day, following each metric's [AggregationKind].
 * Pure and deterministic; shared by the real repository and the fakes.
 */
object DailySeriesBuilder {
    /**
     * Builds a series for [metric] over [days].
     *
     * @param totals for [AggregationKind.SUM] metrics, the source's deduplicated daily totals. When null, readings are summed,
     *   which is only correct for a single origin and is meant for fakes.
     */
    fun build(
        metric: MetricId,
        days: ClosedRange<LocalDate>,
        measurements: List<Measurement>,
        totals: Map<LocalDate, Double>? = null
    ): DailySeries {
        val aggregation = MetricCatalog[metric].aggregation
        val byDay = measurements.filter { it.metric == metric }.groupBy { it.start.localDate }
        val values =
            dates(days).map { date ->
                val readings = byDay[date].orEmpty()
                if (aggregation == AggregationKind.SUM && totals != null) {
                    totals[date]?.let { DailyValue.Present(date, it, sampleCount = readings.size) } ?: DailyValue.Missing(date)
                } else {
                    aggregate(date, aggregation, readings)
                }
            }
        return DailySeries(metric, values)
    }

    /**
     * Builds a [AggregationKind.RANGE] series from the source's daily ranges: the day's average as the value, with its min and
     * max. Used for heart rate, whose raw samples are not cached.
     */
    fun buildFromRanges(metric: MetricId, days: ClosedRange<LocalDate>, ranges: Map<LocalDate, DailyRange>): DailySeries {
        val values =
            dates(days).map { date ->
                ranges[date]?.let { r ->
                    DailyValue.Present(
                        date,
                        r.average,
                        min = r.min,
                        max = r.max,
                        sampleCount = r.sampleCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    )
                } ?: DailyValue.Missing(date)
            }
        return DailySeries(metric, values)
    }

    /**
     * Builds the [MetricId.SLEEP_DURATION] series in seconds asleep, from main sleeps only (see [SleepNights]). A main sleep
     * counts toward the day it ends on. Naps are left out, split nights are joined, and overlapping sessions count once.
     * A day with only naps is missing, not short.
     */
    fun buildSleep(days: ClosedRange<LocalDate>, sessions: List<SleepSession>): DailySeries {
        val byDay = SleepNights.assemble(sessions).groupBy { it.wakeDate }
        val values =
            dates(days).map { date ->
                val sleeps = byDay[date]
                if (sleeps.isNullOrEmpty()) {
                    DailyValue.Missing(date)
                } else {
                    DailyValue.Present(date, sleeps.sumOf { it.asleep.seconds }.toDouble(), sampleCount = sleeps.sumOf { it.sessions.size })
                }
            }
        return DailySeries(MetricId.SLEEP_DURATION, values)
    }

    private fun aggregate(date: LocalDate, aggregation: AggregationKind, readings: List<Measurement>): DailyValue {
        if (readings.isEmpty()) return DailyValue.Missing(date)
        val values = readings.map { it.value }
        return when (aggregation) {
            AggregationKind.SUM, AggregationKind.DURATION -> DailyValue.Present(date, values.sum(), sampleCount = values.size)

            AggregationKind.AVERAGE -> DailyValue.Present(date, values.average(), sampleCount = values.size)

            AggregationKind.RANGE ->
                DailyValue.Present(date, values.average(), min = values.min(), max = values.max(), sampleCount = values.size)

            AggregationKind.LATEST ->
                DailyValue.Present(date, readings.maxBy { it.start.instant }.value, sampleCount = values.size)
        }
    }

    private fun dates(days: ClosedRange<LocalDate>): List<LocalDate> =
        generateSequence(days.start) { it.plusDays(1) }.takeWhile { !it.isAfter(days.endInclusive) }.toList()
}
