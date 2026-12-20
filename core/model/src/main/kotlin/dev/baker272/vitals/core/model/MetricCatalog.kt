package dev.baker272.vitals.core.model

/** The single source of truth for metric descriptors. Every [MetricId] has exactly one descriptor here. */
object MetricCatalog {
    /** Window for metrics with a reading most days: four weeks, so every weekday appears four times. */
    private const val DAILY_WINDOW_DAYS = 28

    /** A daily baseline needs half its window with data, so a few days off the watch do not hide it. */
    private const val DAILY_MINIMUM_DAYS = 14

    /** Window for occasional readings: eight weeks, so a weekly weigh-in yields about eight readings. */
    private const val OCCASIONAL_WINDOW_DAYS = 56

    /** An occasional baseline appears after four readings, about a month of weekly weigh-ins. */
    private const val OCCASIONAL_MINIMUM_DAYS = 4

    private fun daily(minimumHalfWidth: Double) =
        TypicalRangePolicy.PersonalBaseline(DAILY_WINDOW_DAYS, DAILY_MINIMUM_DAYS, minimumHalfWidth, ReadingCadence.DAILY)

    private fun occasional(minimumHalfWidth: Double) =
        TypicalRangePolicy.PersonalBaseline(OCCASIONAL_WINDOW_DAYS, OCCASIONAL_MINIMUM_DAYS, minimumHalfWidth, ReadingCadence.OCCASIONAL)

    /** All descriptors, in default display order. */
    val all: List<MetricDescriptor> =
        listOf(
            MetricDescriptor(MetricId.STEPS, "Steps", MetricUnit.COUNT, AggregationKind.SUM, ChartKind.BAR, daily(500.0)),
            MetricDescriptor(MetricId.DISTANCE, "Distance", MetricUnit.METERS, AggregationKind.SUM, ChartKind.BAR, daily(400.0)),
            MetricDescriptor(
                MetricId.FLOORS_CLIMBED,
                "Floors climbed",
                MetricUnit.COUNT,
                AggregationKind.SUM,
                ChartKind.BAR,
                daily(2.0)
            ),
            MetricDescriptor(
                MetricId.ACTIVE_CALORIES,
                "Active calories",
                MetricUnit.KILOCALORIES,
                AggregationKind.SUM,
                ChartKind.BAR,
                daily(50.0)
            ),
            MetricDescriptor(
                MetricId.TOTAL_CALORIES,
                "Total calories",
                MetricUnit.KILOCALORIES,
                AggregationKind.SUM,
                ChartKind.BAR,
                daily(100.0)
            ),
            MetricDescriptor(
                MetricId.HEART_RATE,
                "Heart rate",
                MetricUnit.BEATS_PER_MINUTE,
                AggregationKind.RANGE,
                ChartKind.RANGE_BAND,
                TypicalRangePolicy.None
            ),
            MetricDescriptor(
                MetricId.RESTING_HEART_RATE,
                "Resting heart rate",
                MetricUnit.BEATS_PER_MINUTE,
                AggregationKind.LATEST,
                ChartKind.LINE,
                daily(2.0)
            ),
            MetricDescriptor(
                MetricId.HEART_RATE_VARIABILITY,
                "Heart rate variability",
                MetricUnit.MILLISECONDS,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                daily(4.0)
            ),
            MetricDescriptor(
                MetricId.OXYGEN_SATURATION,
                "Blood oxygen",
                MetricUnit.PERCENT,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                daily(1.0)
            ),
            MetricDescriptor(
                MetricId.RESPIRATORY_RATE,
                "Respiratory rate",
                MetricUnit.BREATHS_PER_MINUTE,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                daily(0.5)
            ),
            MetricDescriptor(
                MetricId.SKIN_TEMPERATURE_DELTA,
                "Skin temperature change",
                MetricUnit.DEGREES_CELSIUS_DELTA,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                daily(0.2)
            ),
            MetricDescriptor(
                MetricId.SLEEP_DURATION,
                "Sleep",
                MetricUnit.SECONDS,
                AggregationKind.DURATION,
                ChartKind.SLEEP_STAGES,
                daily(1800.0)
            ),
            MetricDescriptor(
                MetricId.WEIGHT,
                "Weight",
                MetricUnit.KILOGRAMS,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                occasional(0.5)
            ),
            MetricDescriptor(MetricId.BODY_FAT, "Body fat", MetricUnit.PERCENT, AggregationKind.LATEST, ChartKind.POINTS, occasional(0.5)),
            MetricDescriptor(
                MetricId.VO2_MAX,
                "VO2 max",
                MetricUnit.ML_PER_KG_PER_MINUTE,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                occasional(1.0)
            ),
            MetricDescriptor(
                MetricId.BLOOD_PRESSURE_SYSTOLIC,
                "Blood pressure, systolic",
                MetricUnit.MILLIMETERS_OF_MERCURY,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                occasional(4.0)
            ),
            MetricDescriptor(
                MetricId.BLOOD_PRESSURE_DIASTOLIC,
                "Blood pressure, diastolic",
                MetricUnit.MILLIMETERS_OF_MERCURY,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                occasional(3.0)
            ),
            MetricDescriptor(MetricId.ENERGY_SCORE, "Energy score", MetricUnit.SCORE, AggregationKind.LATEST, ChartKind.LINE, daily(5.0)),
            MetricDescriptor(MetricId.SLEEP_SCORE, "Sleep score", MetricUnit.SCORE, AggregationKind.LATEST, ChartKind.LINE, daily(5.0)),
            MetricDescriptor(
                MetricId.SKIN_TEMPERATURE,
                "Skin temperature",
                MetricUnit.DEGREES_CELSIUS,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                daily(0.2)
            ),
            MetricDescriptor(MetricId.ACTIVE_TIME, "Active time", MetricUnit.SECONDS, AggregationKind.SUM, ChartKind.BAR, daily(900.0))
        )

    private val byId: Map<MetricId, MetricDescriptor> = all.associateBy(MetricDescriptor::id)

    /** Returns the descriptor for [id]. Every [MetricId] is guaranteed to have one. */
    operator fun get(id: MetricId): MetricDescriptor = byId.getValue(id)
}
