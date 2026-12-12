package dev.baker272.vitals.core.model

/** The single source of truth for metric descriptors. Every [MetricId] has exactly one descriptor here. */
object MetricCatalog {
    private val baseline = TypicalRangePolicy.PersonalBaseline(windowDays = 28, minimumDays = 14)
    private val sparseBaseline = TypicalRangePolicy.PersonalBaseline(windowDays = 28, minimumDays = 4)

    /** All descriptors, in default display order. */
    val all: List<MetricDescriptor> =
        listOf(
            MetricDescriptor(MetricId.STEPS, "Steps", MetricUnit.COUNT, AggregationKind.SUM, ChartKind.BAR, baseline),
            MetricDescriptor(MetricId.DISTANCE, "Distance", MetricUnit.METERS, AggregationKind.SUM, ChartKind.BAR, baseline),
            MetricDescriptor(
                MetricId.FLOORS_CLIMBED,
                "Floors climbed",
                MetricUnit.COUNT,
                AggregationKind.SUM,
                ChartKind.BAR,
                baseline
            ),
            MetricDescriptor(
                MetricId.ACTIVE_CALORIES,
                "Active calories",
                MetricUnit.KILOCALORIES,
                AggregationKind.SUM,
                ChartKind.BAR,
                baseline
            ),
            MetricDescriptor(
                MetricId.TOTAL_CALORIES,
                "Total calories",
                MetricUnit.KILOCALORIES,
                AggregationKind.SUM,
                ChartKind.BAR,
                baseline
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
                baseline
            ),
            MetricDescriptor(
                MetricId.HEART_RATE_VARIABILITY,
                "Heart rate variability",
                MetricUnit.MILLISECONDS,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                baseline
            ),
            MetricDescriptor(
                MetricId.OXYGEN_SATURATION,
                "Blood oxygen",
                MetricUnit.PERCENT,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                baseline
            ),
            MetricDescriptor(
                MetricId.RESPIRATORY_RATE,
                "Respiratory rate",
                MetricUnit.BREATHS_PER_MINUTE,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                baseline
            ),
            MetricDescriptor(
                MetricId.SKIN_TEMPERATURE_DELTA,
                "Skin temperature change",
                MetricUnit.DEGREES_CELSIUS_DELTA,
                AggregationKind.AVERAGE,
                ChartKind.LINE,
                baseline
            ),
            MetricDescriptor(
                MetricId.SLEEP_DURATION,
                "Sleep",
                MetricUnit.SECONDS,
                AggregationKind.DURATION,
                ChartKind.SLEEP_STAGES,
                baseline
            ),
            MetricDescriptor(
                MetricId.WEIGHT,
                "Weight",
                MetricUnit.KILOGRAMS,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                sparseBaseline
            ),
            MetricDescriptor(MetricId.BODY_FAT, "Body fat", MetricUnit.PERCENT, AggregationKind.LATEST, ChartKind.POINTS, sparseBaseline),
            MetricDescriptor(
                MetricId.VO2_MAX,
                "VO2 max",
                MetricUnit.ML_PER_KG_PER_MINUTE,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                sparseBaseline
            ),
            MetricDescriptor(
                MetricId.BLOOD_PRESSURE_SYSTOLIC,
                "Blood pressure, systolic",
                MetricUnit.MILLIMETERS_OF_MERCURY,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                sparseBaseline
            ),
            MetricDescriptor(
                MetricId.BLOOD_PRESSURE_DIASTOLIC,
                "Blood pressure, diastolic",
                MetricUnit.MILLIMETERS_OF_MERCURY,
                AggregationKind.LATEST,
                ChartKind.POINTS,
                sparseBaseline
            )
        )

    private val byId: Map<MetricId, MetricDescriptor> = all.associateBy(MetricDescriptor::id)

    /** Returns the descriptor for [id]. Every [MetricId] is guaranteed to have one. */
    operator fun get(id: MetricId): MetricDescriptor = byId.getValue(id)
}
