package dev.baker272.vitals.data.healthconnect.audit

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException

/**
 * Debug-only audit of what Health Connect holds on this phone. Reads every [auditCandidates] type over the last
 * [windowDays] days and keeps counts, times, writing packages and field names. Never keeps or logs a reading.
 */
@OptIn(ExperimentalMindfulnessSessionApi::class)
class HealthConnectAuditor(private val context: Context, private val windowDays: Int = 30) {
    /** Human-readable SDK status, for screens that run before a client exists. */
    fun sdkStatus(): String = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> "available"
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "update required"
        else -> "unavailable"
    }

    /** Runs the audit. Returns a result with an empty entry list if Health Connect is not available. */
    suspend fun run(): AuditResult {
        val now = Instant.now()
        val status = sdkStatus()
        if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
            return AuditResult(status, windowDays, now, emptyMap(), emptyList())
        }
        val client = HealthConnectClient.getOrCreate(context)
        val features =
            mapOf(
                "skin temperature" to HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE,
                "mindfulness session" to HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION,
                "history read" to HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY,
                "background read" to HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND,
                "planned exercise" to HealthConnectFeatures.FEATURE_PLANNED_EXERCISE
            ).mapValues { (_, f) -> client.features.getFeatureStatus(f) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE }
        val granted = client.permissionController.getGrantedPermissions()
        val range = TimeRangeFilter.between(now.minus(Duration.ofDays(windowDays.toLong())), now)
        val entries =
            auditCandidates.map { candidate ->
                when {
                    candidate.feature != null &&
                        client.features.getFeatureStatus(candidate.feature) != HealthConnectFeatures.FEATURE_STATUS_AVAILABLE ->
                        AuditEntry(candidate.name, candidate.permission, AuditState.FEATURE_UNAVAILABLE)

                    candidate.permission !in granted -> AuditEntry(candidate.name, candidate.permission, AuditState.PERMISSION_DENIED)

                    else -> audit(client, candidate, range)
                }
            }
        return AuditResult(status, windowDays, now, features, entries)
    }

    @Suppress("TooGenericExceptionCaught") // The audit must report any failure per type rather than stop.
    private suspend fun audit(
        client: HealthConnectClient,
        candidate: AuditCandidate,
        range: TimeRangeFilter
    ): AuditEntry =
        try {
            val records = readAll(client, candidate, range)
            summarize(candidate, records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuditEntry(candidate.name, candidate.permission, AuditState.ERROR, errorType = e.javaClass.simpleName)
        }

    private suspend fun readAll(client: HealthConnectClient, candidate: AuditCandidate, range: TimeRangeFilter): List<Record> {
        val records = mutableListOf<Record>()
        var pageToken: String? = null
        do {
            val response =
                client.readRecords(
                    ReadRecordsRequest(
                        recordType = candidate.type,
                        timeRangeFilter = range,
                        pageSize = PAGE_SIZE,
                        pageToken = pageToken
                    )
                )
            records += response.records
            pageToken = response.pageToken
        } while (pageToken != null && records.size < MAX_RECORDS)
        return records
    }

    private fun summarize(candidate: AuditCandidate, records: List<Record>): AuditEntry {
        val fieldPresence = mutableMapOf<String, Int>()
        val details = mutableMapOf<String, Int>()
        var newest: Instant? = null
        records.forEach { record ->
            val properties = propertiesOf(record)
            val end = (properties["endTime"] ?: properties["time"]) as? Instant
            if (end != null && (newest == null || end.isAfter(newest))) newest = end
            properties.forEach { (name, value) ->
                if (value != null) fieldPresence.merge(name, 1, Int::plus)
                if (value is Collection<*>) details.merge("$name items", value.size, Int::plus)
            }
            if (record is ExerciseSessionRecord) {
                details.merge("route ${record.exerciseRouteResult.javaClass.simpleName}", 1, Int::plus)
            }
        }
        if (records.size >= MAX_RECORDS) details["capped at"] = MAX_RECORDS
        return AuditEntry(
            name = candidate.name,
            permission = candidate.permission,
            state = AuditState.READ,
            recordCount = records.size,
            newest = newest,
            originPackages = records.groupingBy { it.metadata.dataOrigin.packageName }.eachCount(),
            recordingMethods = records.groupingBy { recordingMethodName(it.metadata.recordingMethod) }.eachCount(),
            deviceTypes = records.groupingBy { deviceTypeName(it.metadata.device?.type) }.eachCount(),
            fieldPresence = fieldPresence,
            detailCounts = details
        )
    }

    /** Public no-argument getters of a record, by property name. Values are inspected for presence only. */
    private fun propertiesOf(record: Record): Map<String, Any?> = record.javaClass.methods
        .filter { it.parameterCount == 0 && it.name.startsWith("get") && it.name !in SKIPPED_GETTERS }
        .filterNot { '$' in it.name || '-' in it.name }
        .associate { it.name.removePrefix("get").replaceFirstChar(Char::lowercaseChar) to it.invoke(record) }

    private fun recordingMethodName(method: Int): String = when (method) {
        Metadata.RECORDING_METHOD_ACTIVELY_RECORDED -> "active"
        Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED -> "automatic"
        Metadata.RECORDING_METHOD_MANUAL_ENTRY -> "manual"
        else -> "unknown"
    }

    private fun deviceTypeName(type: Int?): String = when (type) {
        Device.TYPE_WATCH -> "watch"
        Device.TYPE_PHONE -> "phone"
        Device.TYPE_SCALE -> "scale"
        Device.TYPE_RING -> "ring"
        Device.TYPE_FITNESS_BAND -> "fitness band"
        Device.TYPE_CHEST_STRAP -> "chest strap"
        Device.TYPE_HEAD_MOUNTED -> "head mounted"
        Device.TYPE_SMART_DISPLAY -> "smart display"
        null -> "not set"
        else -> "unknown"
    }

    private companion object {
        const val PAGE_SIZE = 1000
        const val MAX_RECORDS = 20_000
        val SKIPPED_GETTERS = setOf("getClass", "getMetadata")
    }
}
