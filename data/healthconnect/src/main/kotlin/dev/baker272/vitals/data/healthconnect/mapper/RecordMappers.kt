package dev.baker272.vitals.data.healthconnect.mapper

import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import java.time.Instant
import java.time.ZoneOffset

/**
 * Maps a Health Connect record to readings in internal units (see `MetricCatalog`). Percentages stay on a 0 to 100 scale.
 *
 * Series records (heart rate samples, skin temperature deltas) become one reading per sample with source id
 * `<recordId>#<index>`, so a deletion of the record can remove all of them by prefix. Records of types the app does not read
 * map to an empty list.
 */
fun Record.toMeasurements(): List<Measurement> = activityMeasurements() ?: bodyMeasurements() ?: emptyList()

private fun Record.activityMeasurements(): List<Measurement>? = when (this) {
    is StepsRecord -> interval(MetricId.STEPS, span(startTime, startZoneOffset, endTime, endZoneOffset), count.toDouble())

    is DistanceRecord -> interval(MetricId.DISTANCE, span(startTime, startZoneOffset, endTime, endZoneOffset), distance.inMeters)

    is FloorsClimbedRecord -> interval(MetricId.FLOORS_CLIMBED, span(startTime, startZoneOffset, endTime, endZoneOffset), floors)

    is ActiveCaloriesBurnedRecord ->
        interval(MetricId.ACTIVE_CALORIES, span(startTime, startZoneOffset, endTime, endZoneOffset), energy.inKilocalories)

    is TotalCaloriesBurnedRecord ->
        interval(MetricId.TOTAL_CALORIES, span(startTime, startZoneOffset, endTime, endZoneOffset), energy.inKilocalories)

    else -> null
}

private fun Record.bodyMeasurements(): List<Measurement>? = when (this) {
    is HeartRateRecord ->
        samples.mapIndexed { i, s ->
            point("${metadata.id}#$i", MetricId.HEART_RATE, s.time, startZoneOffset, s.beatsPerMinute.toDouble())
        }

    is RestingHeartRateRecord -> listOf(point(MetricId.RESTING_HEART_RATE, time, zoneOffset, beatsPerMinute.toDouble()))

    is HeartRateVariabilityRmssdRecord -> listOf(point(MetricId.HEART_RATE_VARIABILITY, time, zoneOffset, heartRateVariabilityMillis))

    is OxygenSaturationRecord -> listOf(point(MetricId.OXYGEN_SATURATION, time, zoneOffset, percentage.value))

    is RespiratoryRateRecord -> listOf(point(MetricId.RESPIRATORY_RATE, time, zoneOffset, rate))

    is SkinTemperatureRecord ->
        deltas.mapIndexed { i, d ->
            point("${metadata.id}#$i", MetricId.SKIN_TEMPERATURE_DELTA, d.time, startZoneOffset, d.delta.inCelsius)
        }

    is WeightRecord -> listOf(point(MetricId.WEIGHT, time, zoneOffset, weight.inKilograms))

    is BodyFatRecord -> listOf(point(MetricId.BODY_FAT, time, zoneOffset, percentage.value))

    is Vo2MaxRecord -> listOf(point(MetricId.VO2_MAX, time, zoneOffset, vo2MillilitersPerMinuteKilogram))

    is BloodPressureRecord ->
        listOf(
            point("${metadata.id}#systolic", MetricId.BLOOD_PRESSURE_SYSTOLIC, time, zoneOffset, systolic.inMillimetersOfMercury),
            point("${metadata.id}#diastolic", MetricId.BLOOD_PRESSURE_DIASTOLIC, time, zoneOffset, diastolic.inMillimetersOfMercury)
        )

    else -> null
}

/** Health Connect sometimes omits offsets; fall back to UTC so the record still has a stable day. */
internal fun recordTime(instant: Instant, offset: ZoneOffset?) = RecordTime(instant, offset ?: ZoneOffset.UTC)

private fun span(start: Instant, startOffset: ZoneOffset?, end: Instant, endOffset: ZoneOffset?) =
    recordTime(start, startOffset) to recordTime(end, endOffset)

private fun Record.interval(metric: MetricId, span: Pair<RecordTime, RecordTime>, value: Double) =
    listOf(Measurement(metadata.id, metric, span.first, span.second, value, metadata.toOrigin()))

private fun Record.point(metric: MetricId, time: Instant, offset: ZoneOffset?, value: Double) =
    point(metadata.id, metric, time, offset, value)

private fun Record.point(sourceId: String, metric: MetricId, time: Instant, offset: ZoneOffset?, value: Double): Measurement {
    val t = recordTime(time, offset)
    return Measurement(sourceId, metric, t, t, value, metadata.toOrigin())
}
