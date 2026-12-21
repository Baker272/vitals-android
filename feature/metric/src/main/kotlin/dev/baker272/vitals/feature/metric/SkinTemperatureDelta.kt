package dev.baker272.vitals.feature.metric

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.domain.insights.DriftSummaries
import java.time.LocalDate

/**
 * Skin temperature is shown only as a difference from the owner's usual, never as an absolute temperature. This turns the
 * stored series (degrees Celsius) into that difference, in the same unit.
 */
internal object SkinTemperatureDelta {
    /** The series as differences from the usual, or null while there are too few days to know the usual. */
    fun of(series: DailySeries, today: LocalDate): DailySeries? {
        val usual = DriftSummaries.of(series, MetricCatalog[MetricId.SKIN_TEMPERATURE], today)?.baseline?.median ?: return null
        return DailySeries(
            series.metric,
            series.days.map { day ->
                when (day) {
                    is DailyValue.Present -> day.copy(value = day.value - usual, min = day.min?.minus(usual), max = day.max?.minus(usual))
                    is DailyValue.Missing -> day
                }
            }
        )
    }
}
