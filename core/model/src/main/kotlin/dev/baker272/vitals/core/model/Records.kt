package dev.baker272.vitals.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A point in time as recorded: the UTC [instant] plus the [zoneOffset] the record was created in.
 *
 * The owner's "day" for a record is the local date at that offset, so travel and DST never move a reading to another day.
 */
data class RecordTime(val instant: Instant, val zoneOffset: ZoneOffset) {
    /** The owner's local calendar day at the time of the record. */
    val localDate: LocalDate get() = instant.atOffset(zoneOffset).toLocalDate()
}

/** How a record was captured, as reported by the writing app. */
enum class RecordingMethod {
    UNKNOWN,
    ACTIVELY_RECORDED,
    AUTOMATICALLY_RECORDED,
    MANUAL_ENTRY
}

/** The kind of device that produced a record, if the writing app said. */
enum class DeviceKind {
    UNKNOWN,
    WATCH,
    PHONE,
    SCALE,
    RING,
    FITNESS_BAND,
    CHEST_STRAP,
    HEAD_MOUNTED,
    SMART_DISPLAY
}

/**
 * Where a value came from. Stored on every cached row so the UI can always say "from Samsung Health, watch, automatic".
 *
 * @property packageName package of the app that wrote the record into Health Connect.
 */
data class DataOrigin(
    val packageName: String,
    val recordingMethod: RecordingMethod = RecordingMethod.UNKNOWN,
    val deviceKind: DeviceKind = DeviceKind.UNKNOWN
)

/**
 * One reading of a metric in internal units ([MetricDescriptor.unit]).
 *
 * Instantaneous readings have [end] equal to [start]. Interval readings, such as steps over a minute, have [end] after [start].
 *
 * @property sourceId the source's own id for the record, used to dedupe and to apply deletions from the changes feed.
 */
data class Measurement(
    val sourceId: String,
    val metric: MetricId,
    val start: RecordTime,
    val end: RecordTime,
    val value: Double,
    val origin: DataOrigin
) {
    init {
        require(!end.instant.isBefore(start.instant)) { "end must not be before start" }
        require(value.isFinite()) { "value must be finite" }
    }
}

/** A day's value for a metric. Missing data is its own state, never a zero. */
sealed interface DailyValue {
    /** The local day this value belongs to. */
    val date: LocalDate

    /** The day has a value, in internal units. [min] and [max] are set only for [AggregationKind.RANGE] metrics. */
    data class Present(
        override val date: LocalDate,
        val value: Double,
        val min: Double? = null,
        val max: Double? = null,
        val sampleCount: Int
    ) : DailyValue

    /** No data was recorded for the day. Charts draw a gap. */
    data class Missing(override val date: LocalDate) : DailyValue
}

/** A contiguous run of days for one metric, one entry per local day, oldest first. */
data class DailySeries(val metric: MetricId, val days: List<DailyValue>) {
    init {
        require(days.zipWithNext().all { (a, b) -> b.date == a.date.plusDays(1) }) {
            "days must be consecutive and ascending"
        }
    }
}

/** Whether a metric can be shown, and if not, why. */
enum class MetricAvailability {
    AVAILABLE,

    /** The owner has not granted, or has revoked, the read permission. The metric degrades quietly. */
    PERMISSION_MISSING,

    /** Permission is granted but no records exist in the readable window. */
    NO_DATA,

    /** The data source on this phone cannot provide the metric at all. */
    UNSUPPORTED
}
