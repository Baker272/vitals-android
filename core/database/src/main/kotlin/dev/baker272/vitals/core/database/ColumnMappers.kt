package dev.baker272.vitals.core.database

import dev.baker272.vitals.core.database.entity.OriginColumns
import dev.baker272.vitals.core.database.entity.TimeColumns
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import java.time.Instant
import java.time.ZoneOffset

internal fun timeColumns(start: RecordTime, end: RecordTime) = TimeColumns(
    startEpochMs = start.instant.toEpochMilli(),
    startOffsetSeconds = start.zoneOffset.totalSeconds,
    endEpochMs = end.instant.toEpochMilli(),
    endOffsetSeconds = end.zoneOffset.totalSeconds
)

internal val TimeColumns.start get() = RecordTime(Instant.ofEpochMilli(startEpochMs), ZoneOffset.ofTotalSeconds(startOffsetSeconds))
internal val TimeColumns.end get() = RecordTime(Instant.ofEpochMilli(endEpochMs), ZoneOffset.ofTotalSeconds(endOffsetSeconds))

internal fun DataOrigin.toColumns() = OriginColumns(packageName, recordingMethod.name, deviceKind.name)

/** The writer of a cached row, with names this app version does not know read as unknown. */
fun OriginColumns.toModel() = DataOrigin(
    packageName = packageName,
    recordingMethod = enumOrDefault(recordingMethod, RecordingMethod.UNKNOWN),
    deviceKind = enumOrDefault(deviceKind, DeviceKind.UNKNOWN)
)

/** Reads an enum column written by any app version, falling back to [default] for names this version does not know. */
internal inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
