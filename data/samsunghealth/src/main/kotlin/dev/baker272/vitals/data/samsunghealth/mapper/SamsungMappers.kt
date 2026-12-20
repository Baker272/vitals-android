package dev.baker272.vitals.data.samsunghealth.mapper

import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * One Samsung Health data point, reduced to what the mappers need. The SDK adapter in src/sdk builds these, so the mapping
 * logic has no SDK dependency and is tested on public CI with synthetic points.
 *
 * @property values field values keyed by the SDK field name, such as "total_score" or "weight". Only fields a mapper reads
 *   are filled in.
 * @property deviceGroup the SDK device group name, such as "WATCH" or "MOBILE". Never a device name, model or id.
 */
data class SamsungPoint(
    val uid: String,
    val appId: String?,
    val deviceGroup: String?,
    val start: Instant,
    val end: Instant?,
    val zoneOffset: ZoneOffset?,
    val values: Map<String, Any?>
)

/** SDK field names the mappers read. */
object SamsungFields {
    const val ENERGY_SCORE = "total_score"
    const val SLEEP_SCORE = "sleep_score"
    const val SKIN_TEMPERATURE = "temperature"
    const val WEIGHT = "weight"
    const val BODY_FAT = "body_fat"
}

/**
 * Maps Samsung Health points to cached [Measurement]s for the metrics Tier 2 adds. Values stay in internal units. Points
 * without the field are skipped, so a missing reading stays missing and never becomes zero. Never logs values.
 */
class SamsungMappers(private val fallbackZone: ZoneId) {
    /** Daily energy scores, one reading at the start of each day's point. */
    fun energyScores(points: List<SamsungPoint>): List<Measurement> =
        points.mapNotNull { p -> p.number(SamsungFields.ENERGY_SCORE)?.let { measure(p, MetricId.ENERGY_SCORE, it, atEnd = false) } }

    /** Sleep scores, placed at the end of the sleep so the reading lands on the day the owner woke up. */
    fun sleepScores(points: List<SamsungPoint>): List<Measurement> =
        points.mapNotNull { p -> p.number(SamsungFields.SLEEP_SCORE)?.let { measure(p, MetricId.SLEEP_SCORE, it, atEnd = true) } }

    /** Skin temperature readings in degrees Celsius, as measured. Screens show them only as a difference from the usual. */
    fun skinTemperatures(points: List<SamsungPoint>): List<Measurement> = points.mapNotNull { p ->
        p.number(SamsungFields.SKIN_TEMPERATURE)?.takeIf { it in PLAUSIBLE_SKIN_CELSIUS }?.let {
            Measurement("${p.uid}#skin", MetricId.SKIN_TEMPERATURE, p.time(p.start), p.time(p.end ?: p.start), it, origin(p))
        }
    }

    /**
     * Weight and body fat from body composition. Only these two fields are read; skeletal muscle, fat mass, water, BMR and BMI
     * are not cached (W8 review).
     */
    fun bodyComposition(points: List<SamsungPoint>): List<Measurement> = points.flatMap { p ->
        listOfNotNull(
            p.number(SamsungFields.WEIGHT)?.takeIf { it > 0.0 }?.let {
                Measurement("${p.uid}#weight", MetricId.WEIGHT, p.time(p.start), p.time(p.start), it, origin(p))
            },
            p.number(SamsungFields.BODY_FAT)?.takeIf { it in PERCENT }?.let {
                Measurement("${p.uid}#body_fat", MetricId.BODY_FAT, p.time(p.start), p.time(p.start), it, origin(p))
            }
        )
    }

    private fun measure(p: SamsungPoint, metric: MetricId, value: Double, atEnd: Boolean): Measurement? {
        if (value !in PERCENT) return null
        val at = p.time(if (atEnd) p.end ?: p.start else p.start)
        return Measurement("${p.uid}#${metric.key}", metric, at, at, value, origin(p))
    }

    private fun SamsungPoint.time(instant: Instant): RecordTime = RecordTime(instant, zoneOffset ?: fallbackZone.rules.getOffset(instant))

    private fun SamsungPoint.number(field: String): Double? = (values[field] as? Number)?.toDouble()?.takeIf { it.isFinite() }

    /** Samsung does not report how a record was captured, so the method stays unknown. */
    private fun origin(p: SamsungPoint) = DataOrigin(
        packageName = p.appId ?: SAMSUNG_HEALTH_PACKAGE,
        recordingMethod = RecordingMethod.UNKNOWN,
        deviceKind = deviceKind(p.deviceGroup)
    )

    /** Constants shared with the source. */
    companion object {
        /** Samsung Health's package, the writer of every Tier 2 record seen in the audit. */
        const val SAMSUNG_HEALTH_PACKAGE = "com.sec.android.app.shealth"

        private val PERCENT = 0.0..100.0

        /** Drops sensor glitches only. This is not a health threshold and is never shown. */
        private val PLAUSIBLE_SKIN_CELSIUS = 20.0..45.0

        /** Maps an SDK device group name to the app's device kind. */
        fun deviceKind(group: String?): DeviceKind = when (group) {
            "WATCH" -> DeviceKind.WATCH
            "MOBILE" -> DeviceKind.PHONE
            "RING" -> DeviceKind.RING
            "BAND" -> DeviceKind.FITNESS_BAND
            else -> DeviceKind.UNKNOWN
        }
    }
}

/**
 * Cleans daily totals from a Samsung aggregate, such as floors climbed or active time in seconds. Days with no total or a
 * negative or non-finite total are dropped, so they read as missing rather than zero.
 */
fun cleanDailyTotals(totals: Map<java.time.LocalDate, Double?>): Map<java.time.LocalDate, Double> =
    totals.mapNotNull { (day, value) -> value?.takeIf { it.isFinite() && it >= 0.0 }?.let { day to it } }.toMap()
