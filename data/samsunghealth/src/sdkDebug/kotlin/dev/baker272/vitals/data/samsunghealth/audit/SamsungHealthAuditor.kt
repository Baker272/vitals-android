package dev.baker272.vitals.data.samsunghealth.audit

import android.app.Activity
import android.content.Context
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.HealthDataStore
import com.samsung.android.sdk.health.data.data.AggregateOperation
import com.samsung.android.sdk.health.data.data.Field
import com.samsung.android.sdk.health.data.data.HealthDataPoint
import com.samsung.android.sdk.health.data.data.entries.ExerciseSession
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.AggregateRequest
import com.samsung.android.sdk.health.data.request.DataType
import com.samsung.android.sdk.health.data.request.DataTypes
import com.samsung.android.sdk.health.data.request.LocalDateFilter
import com.samsung.android.sdk.health.data.request.LocalTimeFilter
import com.samsung.android.sdk.health.data.request.LocalTimeGroup
import com.samsung.android.sdk.health.data.request.LocalTimeGroupUnit
import com.samsung.android.sdk.health.data.request.ReadDataRequest
import dev.baker272.vitals.data.samsunghealth.BuildConfig
import dev.baker272.vitals.data.samsunghealth.SamsungHealthAvailability
import dev.baker272.vitals.data.samsunghealth.SdkSamsungHealthSource
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException

/**
 * Debug-only audit of what Samsung Health holds for Tier 2 (W9). Reads each audit type over the last [windowDays] days
 * and keeps counts, newest time, writing app ids, device types and field names. Never keeps or logs a reading, and
 * never keeps a device name, model, id or seed (W8 condition A2).
 *
 * Asks for read access only, and only for the types the W8 review cleared. Exercise routes are never read. Nothing
 * reaches the SDK unless Tier 2 is switched on for this debug build ([inBuild]).
 */
class SamsungHealthAuditor(private val context: Context, private val windowDays: Int = DEFAULT_WINDOW_DAYS) {
    /** True when this debug build was made with the SDK and Tier 2 switched on. */
    val inBuild: Boolean = BuildConfig.SAMSUNG_HEALTH_ENABLED

    private val store: HealthDataStore by lazy { HealthDataService.getStore(context) }

    /** Short availability label for the screen and the report. */
    suspend fun availability(): String = if (!inBuild) {
        "switched off in this build"
    } else {
        when (SdkSamsungHealthSource { store }.availability()) {
            SamsungHealthAvailability.AVAILABLE -> "available"
            SamsungHealthAvailability.NOT_INSTALLED -> "not installed"
            SamsungHealthAvailability.UPDATE_REQUIRED -> "update required"
            else -> "unavailable"
        }
    }

    /** Shows the Samsung Health consent screen for read access to the audit types. Returns how many were granted. */
    suspend fun requestReadAccess(activity: Activity): Int {
        check(inBuild) { "Tier 2 is switched off in this build" }
        return store.requestPermissions(readPermissions, activity).size
    }

    /** Runs the audit. Returns a result with no entries when Tier 2 is off or Samsung Health is not available. */
    suspend fun run(): SamsungAuditResult {
        val now = Instant.now()
        val availability = availability()
        if (availability != "available") return SamsungAuditResult(availability, windowDays, now, emptyList())

        val granted = store.getGrantedPermissions(readPermissions).map { it.dataType }.toSet()
        val end = LocalDateTime.ofInstant(now, ZoneId.systemDefault())
        val start = end.minusDays(windowDays.toLong())
        val deviceTypes = DeviceTypeCache(store)
        val entries =
            pointCandidates.map { candidate ->
                if (candidate.type !in granted) {
                    SamsungAuditEntry(candidate.name, SamsungAuditState.PERMISSION_DENIED)
                } else {
                    guarded(candidate.name, aggregateOnly = false) { auditPoints(candidate, start, end, deviceTypes) }
                }
            } +
                aggregateCandidates.map { candidate ->
                    if (candidate.type !in granted) {
                        SamsungAuditEntry(candidate.name, SamsungAuditState.PERMISSION_DENIED, aggregateOnly = true)
                    } else {
                        guarded(candidate.name, aggregateOnly = true) { auditAggregate(candidate, start, end) }
                    }
                }
        return SamsungAuditResult(availability, windowDays, now, entries)
    }

    private suspend fun guarded(name: String, aggregateOnly: Boolean, block: suspend () -> SamsungAuditEntry) = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (
        @Suppress("TooGenericExceptionCaught") e: Exception
    ) {
        // Class name only: SDK messages could carry data (W8 condition, no values in logs or reports).
        SamsungAuditEntry(name, SamsungAuditState.ERROR, aggregateOnly = aggregateOnly, errorType = e.javaClass.simpleName)
    }

    private suspend fun auditPoints(
        candidate: PointCandidate,
        start: LocalDateTime,
        end: LocalDateTime,
        deviceTypes: DeviceTypeCache
    ): SamsungAuditEntry {
        val points = mutableListOf<HealthDataPoint>()
        var token: String? = null
        var pages = 0
        do {
            val response = store.readData(candidate.request(start, end, token))
            points += response.dataList
            token = response.pageToken
            pages++
        } while (!token.isNullOrEmpty() && pages < MAX_PAGES)

        val fields = candidate.type.allFields
        val fieldPresence =
            fields.associate { field -> field.name to points.count { point -> point.has(field) } }.filterValues { it > 0 }
        val details = mutableMapOf<String, Int>()
        if (pages >= MAX_PAGES && !token.isNullOrEmpty()) details["stopped at page cap"] = MAX_PAGES
        details += candidate.details(points)
        return SamsungAuditEntry(
            name = candidate.name,
            state = SamsungAuditState.READ,
            recordCount = points.size,
            newest = points.maxOfOrNull { it.endTime ?: it.startTime },
            writerApps = points.groupingBy { it.dataSource?.appId ?: "unknown" }.eachCount(),
            deviceTypes = points.map { deviceTypes.typeOf(it.dataSource?.deviceId) }.groupingBy { it }.eachCount(),
            fieldPresence = fieldPresence,
            detailCounts = details
        )
    }

    private suspend fun auditAggregate(candidate: AggregateCandidate, start: LocalDateTime, end: LocalDateTime): SamsungAuditEntry {
        val days = candidate.daysWithData(store, LocalTimeFilter.of(start, end))
        return SamsungAuditEntry(
            name = candidate.name,
            state = SamsungAuditState.READ,
            aggregateOnly = true,
            recordCount = days.size,
            newest = days.maxOrNull()
        )
    }

    /** Resolves a data source's device to its type only. Names, models and ids are dropped here and never kept. */
    private class DeviceTypeCache(private val store: HealthDataStore) {
        private val cache = mutableMapOf<String, String>()

        suspend fun typeOf(deviceId: String?): String = if (deviceId.isNullOrEmpty()) {
            "no device"
        } else {
            cache[deviceId] ?: lookUp(deviceId).also { cache[deviceId] = it }
        }

        private suspend fun lookUp(deviceId: String): String = try {
            store.getDeviceManager().getDevice(deviceId)?.deviceType?.toString() ?: "unknown"
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception
        ) {
            "unknown"
        }
    }

    private class PointCandidate(
        val name: String,
        val type: DataType,
        val request: (LocalDateTime, LocalDateTime, String?) -> ReadDataRequest<HealthDataPoint>,
        val details: (List<HealthDataPoint>) -> Map<String, Int> = { emptyMap() }
    )

    /** An aggregate-only type. [daysWithData] returns the end time of each day that has a total, never the total. */
    private class AggregateCandidate(
        val name: String,
        val type: DataType,
        val daysWithData: suspend (HealthDataStore, LocalTimeFilter) -> List<Instant>
    )

    companion object {
        /** Same window as the Health Connect audit. */
        const val DEFAULT_WINDOW_DAYS = 30
        private const val MAX_PAGES = 200

        private fun HealthDataPoint.has(field: Field<*>): Boolean = try {
            @Suppress("UNCHECKED_CAST")
            getValue(field as Field<Any?>) != null
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception
        ) {
            false
        }

        private fun timeRequest(
            builder: () -> ReadDataRequest.DualTimeBuilder<HealthDataPoint>
        ): (LocalDateTime, LocalDateTime, String?) -> ReadDataRequest<HealthDataPoint> = { start, end, token ->
            builder()
                .setLocalTimeFilter(LocalTimeFilter.of(start, end))
                .apply { if (token != null) setPageToken(token) }
                .build()
        }

        private fun sleepDetails(points: List<HealthDataPoint>): Map<String, Int> {
            val sessions = points.flatMap { it.getValue(DataType.SleepType.SESSIONS).orEmpty() }
            val stages = sessions.flatMap { it.stages.orEmpty() }
            return mapOf(
                "sessions" to sessions.size,
                "sessions with stages" to sessions.count { !it.stages.isNullOrEmpty() },
                "stages" to stages.size
            ) + stages.groupingBy { "stage ${it.stage}" }.eachCount()
        }

        private fun exerciseDetails(points: List<HealthDataPoint>): Map<String, Int> {
            // Session totals only. The route is never read (W8: routes and lap locations need their own review).
            val sessions: List<ExerciseSession> = points.flatMap { it.getValue(DataType.ExerciseType.SESSIONS).orEmpty() }
            return mapOf(
                "sessions" to sessions.size,
                "sessions with mean heart rate" to sessions.count { it.meanHeartRate != null },
                "sessions with VO2 max" to sessions.count { it.vo2Max != null },
                "sessions with distance" to sessions.count { it.distance != null }
            )
        }

        private fun seriesDetails(field: Field<out List<*>?>): (List<HealthDataPoint>) -> Map<String, Int> = { points ->
            mapOf("series samples" to points.sumOf { it.getValue(field)?.size ?: 0 })
        }

        private val pointCandidates: List<PointCandidate> =
            listOf(
                PointCandidate(
                    "Energy score",
                    DataTypes.ENERGY_SCORE,
                    { start, end, token ->
                        DataTypes.ENERGY_SCORE.readDataRequestBuilder
                            .setLocalDateFilter(LocalDateFilter.of(start.toLocalDate(), end.toLocalDate().plusDays(1)))
                            .apply { if (token != null) setPageToken(token) }
                            .build()
                    }
                ),
                PointCandidate(
                    "Sleep",
                    DataTypes.SLEEP,
                    timeRequest { DataTypes.SLEEP.readDataRequestBuilder },
                    ::sleepDetails
                ),
                PointCandidate(
                    "Heart rate",
                    DataTypes.HEART_RATE,
                    timeRequest { DataTypes.HEART_RATE.readDataRequestBuilder },
                    seriesDetails(DataType.HeartRateType.SERIES_DATA)
                ),
                PointCandidate(
                    "Blood oxygen",
                    DataTypes.BLOOD_OXYGEN,
                    timeRequest { DataTypes.BLOOD_OXYGEN.readDataRequestBuilder },
                    seriesDetails(DataType.BloodOxygenType.SERIES_DATA)
                ),
                PointCandidate(
                    "Skin temperature",
                    DataTypes.SKIN_TEMPERATURE,
                    timeRequest { DataTypes.SKIN_TEMPERATURE.readDataRequestBuilder },
                    seriesDetails(DataType.SkinTemperatureType.SERIES_DATA)
                ),
                PointCandidate(
                    "Body composition",
                    DataTypes.BODY_COMPOSITION,
                    timeRequest { DataTypes.BODY_COMPOSITION.readDataRequestBuilder }
                ),
                PointCandidate(
                    "Exercise",
                    DataTypes.EXERCISE,
                    timeRequest { DataTypes.EXERCISE.readDataRequestBuilder },
                    ::exerciseDetails
                ),
                PointCandidate(
                    "Floors climbed",
                    DataTypes.FLOORS_CLIMBED,
                    timeRequest { DataTypes.FLOORS_CLIMBED.readDataRequestBuilder }
                ),
                PointCandidate(
                    "Blood pressure",
                    DataTypes.BLOOD_PRESSURE,
                    timeRequest { DataTypes.BLOOD_PRESSURE.readDataRequestBuilder }
                ),
                PointCandidate(
                    "Body temperature",
                    DataTypes.BODY_TEMPERATURE,
                    timeRequest { DataTypes.BODY_TEMPERATURE.readDataRequestBuilder }
                )
            )

        private fun <T : Any> dailyTotals(
            operation: AggregateOperation<T, AggregateRequest.LocalTimeBuilder<T>>
        ): suspend (HealthDataStore, LocalTimeFilter) -> List<Instant> = { store, filter ->
            val request =
                operation.requestBuilder
                    .setLocalTimeFilterWithGroup(filter, LocalTimeGroup.of(LocalTimeGroupUnit.DAILY, 1))
                    .build()
            store.aggregateData(request).dataList.filter { it.value != null }.map { it.endTime }
        }

        private val aggregateCandidates: List<AggregateCandidate> =
            listOf(
                AggregateCandidate("Steps (daily total)", DataTypes.STEPS, dailyTotals(DataType.StepsType.TOTAL)),
                AggregateCandidate(
                    "Activity summary (daily active time)",
                    DataTypes.ACTIVITY_SUMMARY,
                    dailyTotals(DataType.ActivitySummaryType.TOTAL_ACTIVE_TIME)
                )
            )

        /** Read access for every audit type, nothing else. Never write access (scripts/check-samsung-reads-only.sh). */
        private val readPermissions: Set<Permission> =
            (pointCandidates.map { it.type } + aggregateCandidates.map { it.type })
                .map { Permission.of(it, AccessType.READ) }
                .toSet()
    }
}
