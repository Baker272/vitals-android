package dev.baker272.vitals.data.samsunghealth

import android.app.Activity
import com.samsung.android.sdk.health.data.HealthDataStore
import com.samsung.android.sdk.health.data.data.AggregateOperation
import com.samsung.android.sdk.health.data.data.HealthDataPoint
import com.samsung.android.sdk.health.data.error.ErrorCode
import com.samsung.android.sdk.health.data.error.HealthDataException
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.AggregateRequest
import com.samsung.android.sdk.health.data.request.DataType
import com.samsung.android.sdk.health.data.request.DataTypes
import com.samsung.android.sdk.health.data.request.InstantTimeFilter
import com.samsung.android.sdk.health.data.request.LocalDateFilter
import com.samsung.android.sdk.health.data.request.LocalTimeFilter
import com.samsung.android.sdk.health.data.request.LocalTimeGroup
import com.samsung.android.sdk.health.data.request.LocalTimeGroupUnit
import com.samsung.android.sdk.health.data.request.ReadDataRequest
import dev.baker272.vitals.data.samsunghealth.mapper.SamsungFields
import dev.baker272.vitals.data.samsunghealth.mapper.SamsungPoint
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException

/**
 * Tier 2 source backed by the Samsung Health Data SDK. Read-only: it asks for read access only and never calls the SDK's
 * insert, update, delete or device registration functions. Errors keep only their category, never their message.
 * Device details are reduced to the device group name here; names, models, ids and seeds never leave this class.
 *
 * @param store creates the SDK store; only called when the capability is switched on.
 */
internal class SdkSamsungHealthSource(private val store: () -> HealthDataStore) : SamsungHealthSource {
    @Suppress("TooGenericExceptionCaught") // Any SDK failure becomes a calm availability state; cancellation is rethrown.
    override suspend fun availability(): SamsungHealthAvailability = try {
        // Asking which read access is granted connects to Samsung Health without showing any screen.
        store().getGrantedPermissions(readPermissions)
        SamsungHealthAvailability.AVAILABLE
    } catch (e: CancellationException) {
        throw e
    } catch (e: HealthDataException) {
        when (e.errorCode) {
            ErrorCode.ERR_PLATFORM_NOT_INSTALLED -> SamsungHealthAvailability.NOT_INSTALLED
            ErrorCode.ERR_OLD_VERSION_PLATFORM -> SamsungHealthAvailability.UPDATE_REQUIRED
            else -> SamsungHealthAvailability.UNAVAILABLE
        }
    } catch (_: Exception) {
        SamsungHealthAvailability.UNAVAILABLE
    }

    override suspend fun grantedTypes(): Set<SamsungDataType> = typesOf(store().getGrantedPermissions(readPermissions))

    override suspend fun requestReadAccess(activity: Activity): Set<SamsungDataType> =
        typesOf(store().requestPermissions(readPermissions, activity))

    override suspend fun readPoints(type: SamsungDataType, start: Instant, end: Instant): List<SamsungPoint> {
        val fields = POINT_FIELDS[type] ?: return emptyList()
        val devices = DeviceGroups(store())
        val points = mutableListOf<HealthDataPoint>()
        var token: String? = null
        var pages = 0
        do {
            val response = store().readData(request(type, start, end, token))
            points += response.dataList
            token = response.pageToken
            pages++
        } while (!token.isNullOrEmpty() && pages < MAX_PAGES)
        return points.map { p ->
            SamsungPoint(
                uid = p.uid,
                appId = p.dataSource?.appId,
                deviceGroup = devices.groupOf(p.dataSource?.deviceId),
                start = p.startTime,
                end = p.endTime,
                zoneOffset = p.zoneOffset,
                values = fields.mapValues { (_, field) -> p.getValue(field) }
            )
        }
    }

    override suspend fun readDailyTotals(type: SamsungDataType, days: ClosedRange<LocalDate>): Map<LocalDate, Double?> {
        val filter = LocalTimeFilter.of(days.start.atStartOfDay(), days.endInclusive.plusDays(1).atStartOfDay())
        return when (type) {
            SamsungDataType.FLOORS_CLIMBED -> daily(DataType.FloorsClimbedType.TOTAL, filter) { it.toDouble() }

            SamsungDataType.ACTIVITY_SUMMARY ->
                daily(DataType.ActivitySummaryType.TOTAL_ACTIVE_TIME, filter) { it.seconds.toDouble() }

            else -> emptyMap()
        }.filterKeys { it in days }
    }

    private suspend fun <T : Any> daily(
        operation: AggregateOperation<T, AggregateRequest.LocalTimeBuilder<T>>,
        filter: LocalTimeFilter,
        toDouble: (T) -> Double
    ): Map<LocalDate, Double?> {
        val request =
            operation.requestBuilder.setLocalTimeFilterWithGroup(filter, LocalTimeGroup.of(LocalTimeGroupUnit.DAILY, 1)).build()
        return store().aggregateData(request).dataList.associate {
            it.startTime.atZone(ZoneId.systemDefault()).toLocalDate() to
                it.value?.let(toDouble)
        }
    }

    private fun request(type: SamsungDataType, start: Instant, end: Instant, token: String?): ReadDataRequest<HealthDataPoint> =
        when (type) {
            SamsungDataType.ENERGY_SCORE -> {
                // Energy scores are daily, filtered by the owner's local date.
                val zone = ZoneId.systemDefault()
                DataTypes.ENERGY_SCORE.readDataRequestBuilder
                    .setLocalDateFilter(LocalDateFilter.of(start.atZone(zone).toLocalDate(), end.atZone(zone).toLocalDate().plusDays(1)))
                    .apply { if (token != null) setPageToken(token) }
                    .build()
            }

            else ->
                timeBuilder(type)
                    .setInstantTimeFilter(InstantTimeFilter.of(start, end))
                    .apply { if (token != null) setPageToken(token) }
                    .build()
        }

    private fun timeBuilder(type: SamsungDataType): ReadDataRequest.DualTimeBuilder<HealthDataPoint> = when (type) {
        SamsungDataType.SLEEP -> DataTypes.SLEEP.readDataRequestBuilder
        SamsungDataType.SKIN_TEMPERATURE -> DataTypes.SKIN_TEMPERATURE.readDataRequestBuilder
        SamsungDataType.BODY_COMPOSITION -> DataTypes.BODY_COMPOSITION.readDataRequestBuilder
        else -> error("$type is not read as data points")
    }

    /** Device group names only. The lookup result's name, model and id are dropped here (W8 condition A2). */
    private class DeviceGroups(private val store: HealthDataStore) {
        private val cache = mutableMapOf<String, String?>()

        @Suppress("TooGenericExceptionCaught", "SwallowedException") // An unknown device only loses its kind.
        suspend fun groupOf(deviceId: String?): String? {
            if (deviceId.isNullOrEmpty()) return null
            if (deviceId !in cache) {
                cache[deviceId] =
                    try {
                        store.getDeviceManager().getDevice(deviceId)?.deviceType?.toString()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
            }
            return cache[deviceId]
        }
    }

    private companion object {
        const val MAX_PAGES = 200

        val SDK_TYPES: Map<SamsungDataType, DataType> =
            mapOf(
                SamsungDataType.ENERGY_SCORE to DataTypes.ENERGY_SCORE,
                SamsungDataType.SLEEP to DataTypes.SLEEP,
                SamsungDataType.SKIN_TEMPERATURE to DataTypes.SKIN_TEMPERATURE,
                SamsungDataType.FLOORS_CLIMBED to DataTypes.FLOORS_CLIMBED,
                SamsungDataType.ACTIVITY_SUMMARY to DataTypes.ACTIVITY_SUMMARY,
                SamsungDataType.BODY_COMPOSITION to DataTypes.BODY_COMPOSITION
            )

        /** Read access for the Tier 2 types only. Never write access (scripts/check-samsung-reads-only.sh). */
        val readPermissions: Set<Permission> = SDK_TYPES.values.map { Permission.of(it, AccessType.READ) }.toSet()

        /** The only fields read from each point type. Body composition is limited to weight and body fat (W8). */
        val POINT_FIELDS =
            mapOf(
                SamsungDataType.ENERGY_SCORE to mapOf(SamsungFields.ENERGY_SCORE to DataType.EnergyScoreType.ENERGY_SCORE),
                SamsungDataType.SLEEP to mapOf(SamsungFields.SLEEP_SCORE to DataType.SleepType.SLEEP_SCORE),
                SamsungDataType.SKIN_TEMPERATURE to
                    mapOf(SamsungFields.SKIN_TEMPERATURE to DataType.SkinTemperatureType.SKIN_TEMPERATURE),
                SamsungDataType.BODY_COMPOSITION to
                    mapOf(
                        SamsungFields.WEIGHT to DataType.BodyCompositionType.WEIGHT,
                        SamsungFields.BODY_FAT to DataType.BodyCompositionType.BODY_FAT
                    )
            )

        fun typesOf(permissions: Set<Permission>): Set<SamsungDataType> {
            val granted = permissions.filter { it.accessType == AccessType.READ }.map { it.dataType }.toSet()
            return SDK_TYPES.filterValues { it in granted }.keys
        }
    }
}
