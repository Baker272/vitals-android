package dev.baker272.vitals.core.model

/**
 * Stable identifier of every metric the app can show.
 *
 * The [key] is persisted in the database and settings, so it must never change once released.
 */
enum class MetricId(val key: String) {
    STEPS("steps"),
    DISTANCE("distance"),
    FLOORS_CLIMBED("floors_climbed"),
    ACTIVE_CALORIES("active_calories"),
    TOTAL_CALORIES("total_calories"),
    HEART_RATE("heart_rate"),
    RESTING_HEART_RATE("resting_heart_rate"),
    HEART_RATE_VARIABILITY("hrv_rmssd"),
    OXYGEN_SATURATION("oxygen_saturation"),
    RESPIRATORY_RATE("respiratory_rate"),
    SKIN_TEMPERATURE_DELTA("skin_temperature_delta"),
    SLEEP_DURATION("sleep_duration"),
    WEIGHT("weight"),
    BODY_FAT("body_fat"),
    VO2_MAX("vo2_max"),
    BLOOD_PRESSURE_SYSTOLIC("bp_systolic"),
    BLOOD_PRESSURE_DIASTOLIC("bp_diastolic"),

    /** Samsung Health's daily energy score (Tier 2). */
    ENERGY_SCORE("energy_score"),

    /** Samsung Health's score for a night's sleep (Tier 2), placed on the local day the owner woke up. */
    SLEEP_SCORE("sleep_score"),

    /** Skin temperature as measured, in degrees Celsius (Tier 2). Screens show it only as a difference from the usual range. */
    SKIN_TEMPERATURE("skin_temperature"),

    /** Time spent active in a day (Tier 2). */
    ACTIVE_TIME("active_time")
    ;

    /** Lookup helpers for persisted keys. */
    companion object {
        private val byKey = entries.associateBy(MetricId::key)

        /** Returns the metric for a persisted [key], or null if the key is unknown to this version. */
        fun fromKey(key: String): MetricId? = byKey[key]
    }
}

/**
 * Internal unit of a metric. Values are always stored in these units and converted only at the UI edge.
 */
enum class MetricUnit {
    COUNT,
    METERS,
    KILOCALORIES,
    BEATS_PER_MINUTE,
    MILLISECONDS,
    PERCENT,
    BREATHS_PER_MINUTE,
    DEGREES_CELSIUS_DELTA,
    SECONDS,
    KILOGRAMS,
    ML_PER_KG_PER_MINUTE,
    MILLIMETERS_OF_MERCURY,

    /** A source's own 0 to 100 score, such as Samsung Health's energy or sleep score. */
    SCORE,

    /** An absolute temperature. Displayed in degrees Fahrenheit or Celsius by unit system. */
    DEGREES_CELSIUS
}

/** How raw samples of a metric roll up into one value per local day. */
enum class AggregationKind {
    /** Daily total, computed with the Health Connect aggregate API so cross-origin deduplication applies. */
    SUM,

    /** Mean of the day's samples. */
    AVERAGE,

    /** Lowest, highest and mean of the day's samples. */
    RANGE,

    /** The most recent sample of the day, for spot measurements such as weight. */
    LATEST,

    /** Total duration of the day's sessions. */
    DURATION
}

/** Default chart shape for a metric's daily series. */
enum class ChartKind {
    BAR,
    LINE,
    RANGE_BAND,
    POINTS,
    SLEEP_STAGES
}

/**
 * How the "usual range" for a metric is derived. The maths lives in `:domain:insights`; this only says which policy applies.
 */
sealed interface TypicalRangePolicy {
    /** No typical range is shown, for example for metrics with too few readings to be meaningful. */
    data object None : TypicalRangePolicy

    /**
     * A rolling personal baseline over [windowDays] local days, available once at least [minimumDays] days have data.
     *
     * @property minimumHalfWidth smallest distance, in the metric's internal unit, between the median and either edge
     *   of the usual range. It stops very consistent readings from producing a range so narrow that normal noise
     *   looks like a change.
     * @property cadence how often the metric is expected to have a reading, which sets how drift tolerates gaps.
     */
    data class PersonalBaseline(
        val windowDays: Int,
        val minimumDays: Int,
        val minimumHalfWidth: Double = 0.0,
        val cadence: ReadingCadence = ReadingCadence.DAILY
    ) : TypicalRangePolicy {
        init {
            require(windowDays > 0) { "windowDays must be positive" }
            require(minimumDays in 1..windowDays) { "minimumDays must be within 1..windowDays" }
            require(minimumHalfWidth.isFinite() && minimumHalfWidth >= 0.0) { "minimumHalfWidth must be finite and not negative" }
        }
    }
}

/** How often a metric is expected to have a reading. */
enum class ReadingCadence {
    /** Most days, for example anything the watch records continuously or every night. */
    DAILY,

    /** Now and then, for example a weigh-in or a manual blood pressure reading. */
    OCCASIONAL
}

/**
 * Everything the app needs to know to read, store, aggregate and chart one metric.
 *
 * Adding a metric is one descriptor in [MetricCatalog] plus one mapper in the data layer.
 *
 * @property label English display name. UI modules may override it with a localized string resource keyed by [id].
 */
data class MetricDescriptor(
    val id: MetricId,
    val label: String,
    val unit: MetricUnit,
    val aggregation: AggregationKind,
    val chartKind: ChartKind,
    val typicalRange: TypicalRangePolicy
)
