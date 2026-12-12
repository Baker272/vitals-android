package dev.baker272.vitals.data.healthconnect

import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import dev.baker272.vitals.core.model.MetricId
import kotlin.reflect.KClass

/** The Health Connect record type each metric is read from. */
internal val METRIC_RECORD_TYPES: Map<MetricId, KClass<out Record>> =
    mapOf(
        MetricId.STEPS to StepsRecord::class,
        MetricId.DISTANCE to DistanceRecord::class,
        MetricId.FLOORS_CLIMBED to FloorsClimbedRecord::class,
        MetricId.ACTIVE_CALORIES to ActiveCaloriesBurnedRecord::class,
        MetricId.TOTAL_CALORIES to TotalCaloriesBurnedRecord::class,
        MetricId.HEART_RATE to HeartRateRecord::class,
        MetricId.RESTING_HEART_RATE to RestingHeartRateRecord::class,
        MetricId.HEART_RATE_VARIABILITY to HeartRateVariabilityRmssdRecord::class,
        MetricId.OXYGEN_SATURATION to OxygenSaturationRecord::class,
        MetricId.RESPIRATORY_RATE to RespiratoryRateRecord::class,
        MetricId.SKIN_TEMPERATURE_DELTA to SkinTemperatureRecord::class,
        MetricId.SLEEP_DURATION to SleepSessionRecord::class,
        MetricId.WEIGHT to WeightRecord::class,
        MetricId.BODY_FAT to BodyFatRecord::class,
        MetricId.VO2_MAX to Vo2MaxRecord::class,
        MetricId.BLOOD_PRESSURE_SYSTOLIC to BloodPressureRecord::class,
        MetricId.BLOOD_PRESSURE_DIASTOLIC to BloodPressureRecord::class
    )

/** Workouts are not a metric but need their own read permission. */
internal val WORKOUT_PERMISSION: String = HealthPermission.getReadPermission(ExerciseSessionRecord::class)

/** The read permission that unlocks [metric]. */
fun readPermission(metric: MetricId): String = HealthPermission.getReadPermission(METRIC_RECORD_TYPES.getValue(metric))

/** Converts a SUM metric's aggregate result to internal units. */
internal class DailyTotalMetric<T : Any>(val aggregate: AggregateMetric<T>, val toInternal: (T) -> Double) {
    /** This metric's value in [result] in internal units, or null if the slice had no data. */
    fun valueIn(result: AggregationResult): Double? = result[aggregate]?.let(toInternal)
}

/** Aggregate metrics for every SUM metric, so Health Connect's cross-origin deduplication applies. */
internal val DAILY_TOTAL_METRICS: Map<MetricId, DailyTotalMetric<*>> =
    mapOf(
        MetricId.STEPS to DailyTotalMetric(StepsRecord.COUNT_TOTAL) { it.toDouble() },
        MetricId.DISTANCE to DailyTotalMetric(DistanceRecord.DISTANCE_TOTAL, Length::inMeters),
        MetricId.FLOORS_CLIMBED to DailyTotalMetric(FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL) { it },
        MetricId.ACTIVE_CALORIES to DailyTotalMetric(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, Energy::inKilocalories),
        MetricId.TOTAL_CALORIES to DailyTotalMetric(TotalCaloriesBurnedRecord.ENERGY_TOTAL, Energy::inKilocalories)
    )

/** Aggregate metrics that give a RANGE metric's daily range without reading its raw samples. */
internal class DailyRangeMetric(
    val min: AggregateMetric<Long>,
    val max: AggregateMetric<Long>,
    val average: AggregateMetric<Long>,
    val count: AggregateMetric<Long>
) {
    /** Every aggregate this range needs, for one request. */
    val all: Set<AggregateMetric<Long>> = setOf(min, max, average, count)
}

/** Daily range aggregates for every RANGE metric. */
internal val DAILY_RANGE_METRICS: Map<MetricId, DailyRangeMetric> =
    mapOf(
        MetricId.HEART_RATE to
            DailyRangeMetric(HeartRateRecord.BPM_MIN, HeartRateRecord.BPM_MAX, HeartRateRecord.BPM_AVG, HeartRateRecord.MEASUREMENTS_COUNT)
    )
