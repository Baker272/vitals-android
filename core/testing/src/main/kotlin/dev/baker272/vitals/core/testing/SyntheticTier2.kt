package dev.baker272.vitals.core.testing

import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.random.Random

/** The Samsung-only metrics (Tier 2), as an overlay so the base datasets and their goldens stay as they are. */
val TIER2_METRICS: Set<MetricId> =
    setOf(MetricId.ENERGY_SCORE, MetricId.SLEEP_SCORE, MetricId.SKIN_TEMPERATURE, MetricId.FLOORS_CLIMBED, MetricId.ACTIVE_TIME)

/** The writing app of the synthetic Tier 2 rows. */
val SYNTHETIC_SAMSUNG_HEALTH = DataOrigin("com.sec.android.app.shealth", RecordingMethod.AUTOMATICALLY_RECORDED, DeviceKind.WATCH)

/**
 * This dataset plus 30 days of synthetic Tier 2 readings: energy and sleep scores, skin temperature in degrees Celsius,
 * floors and active time. Numbers come from a fixed seed and look synthetic on purpose.
 */
@Suppress("MagicNumber") // Synthetic value ranges.
fun SyntheticDataset.withTier2Metrics(
    end: LocalDate = SyntheticDatasets.DEFAULT_END,
    offset: ZoneOffset = SyntheticDatasets.DEFAULT_OFFSET
): SyntheticDataset {
    val random = Random(TIER2_SEED)
    val extra = mutableListOf<Measurement>()
    repeat(30) { index ->
        val date = end.minusDays((29 - index).toLong())
        val time = RecordTime(date.atTime(LocalTime.of(7, 30)).toInstant(offset), offset)
        fun add(metric: MetricId, value: Double) {
            extra += Measurement("tier2-${metric.key}-$index", metric, time, time, value, SYNTHETIC_SAMSUNG_HEALTH)
        }
        add(MetricId.ENERGY_SCORE, random.nextInt(60, 86).toDouble())
        add(MetricId.SLEEP_SCORE, random.nextInt(65, 92).toDouble())
        add(MetricId.SKIN_TEMPERATURE, 33.0 + random.nextInt(-4, 5) / 10.0)
        add(MetricId.FLOORS_CLIMBED, random.nextInt(2, 14).toDouble())
        add(MetricId.ACTIVE_TIME, random.nextInt(40, 90) * 60.0)
    }
    return copy(name = "$name with tier 2", measurements = measurements + extra)
}

private const val TIER2_SEED = 77
