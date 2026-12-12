package dev.baker272.vitals.domain.insights

import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.ChartKind
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricDescriptor
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.core.model.ReadingCadence
import dev.baker272.vitals.core.model.TypicalRangePolicy
import java.time.LocalDate

/** Synthetic fixtures. Values are deliberately round and unrealistic so they can never be mistaken for real data. */
internal object Fixtures {
    val START: LocalDate = LocalDate.of(2030, 1, 1)

    val DAILY_POLICY = TypicalRangePolicy.PersonalBaseline(windowDays = 28, minimumDays = 14)

    val OCCASIONAL_POLICY =
        TypicalRangePolicy.PersonalBaseline(windowDays = 56, minimumDays = 4, cadence = ReadingCadence.OCCASIONAL)

    val DAILY_METRIC = descriptor(MetricId.RESTING_HEART_RATE, AggregationKind.LATEST, DAILY_POLICY)

    val OCCASIONAL_METRIC = descriptor(MetricId.WEIGHT, AggregationKind.LATEST, OCCASIONAL_POLICY)

    fun descriptor(id: MetricId, aggregation: AggregationKind, policy: TypicalRangePolicy) =
        MetricDescriptor(id, "Synthetic", MetricUnit.COUNT, aggregation, ChartKind.LINE, policy)

    /** One entry per day from [start]; null is a missing day. */
    fun series(values: List<Double?>, metric: MetricId = MetricId.RESTING_HEART_RATE, start: LocalDate = START) = DailySeries(
        metric,
        values.mapIndexed { i, v ->
            val date = start.plusDays(i.toLong())
            if (v == null) DailyValue.Missing(date) else DailyValue.Present(date, v, sampleCount = 1)
        }
    )

    /** 28 days alternating 100 and 110: median 105, usual range 100 to 110 with no minimum half width. */
    val STEADY_28: List<Double?> = List(28) { if (it % 2 == 0) 100.0 else 110.0 }

    /** The day after [values] ends. */
    fun dayAfter(values: List<Double?>, start: LocalDate = START): LocalDate = start.plusDays(values.size.toLong())

    /** The last day of [values]. */
    fun lastDay(values: List<Double?>, start: LocalDate = START): LocalDate = start.plusDays(values.size - 1L)
}
