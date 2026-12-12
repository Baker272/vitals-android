@file:Suppress("MagicNumber") // Synthetic fixture values.

package dev.baker272.vitals.data.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.aggregate.AggregationResultGroupedByDuration
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ChangesResponse
import androidx.health.connect.client.response.InsertRecordsResponse
import androidx.health.connect.client.response.ReadRecordResponse
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.time.TimeRangeFilter
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SourceChanges
import dev.baker272.vitals.data.healthconnect.mapper.RecordMapper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.reflect.KClass
import kotlinx.coroutines.test.runTest
import org.junit.Test

class HealthConnectSourceTest {
    private val offset = ZoneOffset.ofHours(-5)
    private val watch = Device(type = Device.TYPE_WATCH)
    private val client = FakeClient()
    private var status = HealthConnectClient.SDK_AVAILABLE
    private val source = HealthConnectSource({ status }, { client }, RecordMapper(ZoneId.of("America/New_York")))

    private fun steps(id: String, start: String, count: Long): StepsRecord {
        val t = Instant.parse(start)
        return StepsRecord(t, offset, t.plusSeconds(600), offset, count, Metadata.autoRecordedWithId(id, watch))
    }

    @Test
    fun availabilityFollowsSdkStatus() = runTest {
        assertThat(source.availability()).isEqualTo(SourceAvailability.AVAILABLE)
        status = HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED
        assertThat(source.availability()).isEqualTo(SourceAvailability.UPDATE_REQUIRED)
        assertThat(source.grantedMetrics()).isEmpty()
        status = HealthConnectClient.SDK_UNAVAILABLE
        assertThat(source.availability()).isEqualTo(SourceAvailability.UNAVAILABLE)
    }

    @Test
    fun grantedMetricsMapFromPermissions() = runTest {
        client.granted =
            setOf(HealthPermission.getReadPermission(StepsRecord::class), HealthPermission.getReadPermission(SleepSessionRecord::class))
        assertThat(source.grantedMetrics()).containsExactly(MetricId.STEPS, MetricId.SLEEP_DURATION)
    }

    @Test
    fun revokedPermissionReadsNothingAndNeverCallsTheClient() = runTest {
        client.records = listOf(steps("a", "2030-01-10T15:00:00Z", 100))
        client.granted = emptySet()
        assertThat(source.readMeasurements(MetricId.STEPS, Instant.EPOCH, Instant.parse("2031-01-01T00:00:00Z"))).isEmpty()
        assertThat(source.readDailyTotals(MetricId.STEPS, LocalDate.of(2030, 1, 10)..LocalDate.of(2030, 1, 10))).isEmpty()
        assertThat(client.readCalls).isEqualTo(0)
    }

    @Test
    fun readsArePagedAndMapped() = runTest {
        client.pageSize = 2
        client.records = (0 until 5).map { steps("s$it", "2030-01-10T1$it:00:00Z", 10L * (it + 1)) }
        val readings = source.readMeasurements(
            MetricId.STEPS,
            Instant.parse("2030-01-10T00:00:00Z"),
            Instant.parse("2030-01-11T00:00:00Z")
        )
        assertThat(readings.map { it.value }).containsExactly(10.0, 20.0, 30.0, 40.0, 50.0).inOrder()
        assertThat(client.readCalls).isEqualTo(3)
    }

    @Test
    fun dailyTotalsUseALocalTimeRangeAndKeyByLocalDate() = runTest {
        // Travel day: Health Connect slices by each record's own offset; the source must ask in local time
        // and key results by the slice's local date.
        client.periodGroups =
            listOf(
                group(LocalDate.of(2030, 1, 10), 100L),
                group(LocalDate.of(2030, 1, 11), 40L),
                AggregationResultGroupedByPeriod(
                    AggregationResult(emptyMap(), emptyMap(), emptySet()),
                    LocalDate.of(2030, 1, 12).atStartOfDay(),
                    LocalDate.of(2030, 1, 13).atStartOfDay()
                )
            )
        val totals = source.readDailyTotals(MetricId.STEPS, LocalDate.of(2030, 1, 10)..LocalDate.of(2030, 1, 12))

        assertThat(totals).containsExactly(LocalDate.of(2030, 1, 10), 100.0, LocalDate.of(2030, 1, 11), 40.0)
        // The request's filter is internal to the SDK, so read it reflectively.
        val filter =
            AggregateGroupByPeriodRequest::class.java
                .getDeclaredField("timeRangeFilter")
                .apply { isAccessible = true }
                .get(client.lastPeriodRequest) as TimeRangeFilter
        assertThat(filter.localStartTime).isEqualTo(LocalDate.of(2030, 1, 10).atStartOfDay())
        assertThat(filter.localEndTime).isEqualTo(LocalDate.of(2030, 1, 13).atStartOfDay())
        assertThat(filter.startTime).isNull()
    }

    @Test
    fun dailyRangesUseHeartRateAggregatesAndSkipEmptyDays() = runTest {
        val day = LocalDate.of(2030, 1, 10)
        val values =
            mapOf(
                HeartRateRecord.BPM_MIN.metricKey to 52L,
                HeartRateRecord.BPM_MAX.metricKey to 131L,
                HeartRateRecord.BPM_AVG.metricKey to 71L,
                HeartRateRecord.MEASUREMENTS_COUNT.metricKey to 288L
            )
        client.periodGroups =
            listOf(
                AggregationResultGroupedByPeriod(
                    AggregationResult(values, emptyMap(), emptySet()),
                    day.atStartOfDay(),
                    day.plusDays(1).atStartOfDay()
                ),
                AggregationResultGroupedByPeriod(
                    AggregationResult(emptyMap(), emptyMap(), emptySet()),
                    day.plusDays(1).atStartOfDay(),
                    day.plusDays(2).atStartOfDay()
                )
            )

        val ranges = source.readDailyRanges(MetricId.HEART_RATE, day..day.plusDays(1))

        assertThat(ranges).containsExactly(day, DailyRange(52.0, 131.0, 71.0, 288L))
        client.granted = client.granted - readPermission(MetricId.HEART_RATE)
        assertThat(source.readDailyRanges(MetricId.HEART_RATE, day..day)).isEmpty()
    }

    @Test
    fun workoutTotalsComeFromAggregatesOverTheSessionForGrantedMetricsOnly() = runTest {
        val t0 = Instant.parse("2030-01-10T23:00:00Z")
        client.records =
            listOf(
                ExerciseSessionRecord(
                    startTime = t0,
                    startZoneOffset = offset,
                    endTime = t0.plusSeconds(1800),
                    endZoneOffset = offset,
                    metadata = Metadata.activelyRecordedWithId("w1", watch),
                    exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
                )
            )
        client.aggregateValues = mapOf(HeartRateRecord.BPM_AVG.metricKey to 141L, HeartRateRecord.BPM_MAX.metricKey to 172L)
        client.aggregateDoubles =
            mapOf(DistanceRecord.DISTANCE_TOTAL.metricKey to 5000.0, ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL.metricKey to 310.0)
        val window = Instant.parse("2030-01-10T00:00:00Z") to Instant.parse("2030-01-12T00:00:00Z")

        val run = source.readWorkouts(window.first, window.second).single()

        assertThat(run.distanceMeters).isEqualTo(5000.0)
        assertThat(run.activeKilocalories).isNotNull()
        assertThat(run.averageHeartRate).isEqualTo(141.0)
        assertThat(run.maxHeartRate).isEqualTo(172.0)

        client.granted = client.granted - readPermission(MetricId.HEART_RATE) - readPermission(MetricId.ACTIVE_CALORIES)
        val limited = source.readWorkouts(window.first, window.second).single()
        assertThat(limited.distanceMeters).isEqualTo(5000.0)
        assertThat(listOf(limited.activeKilocalories, limited.averageHeartRate, limited.maxHeartRate)).containsExactly(null, null, null)
    }

    @Test
    fun changesMapUpsertsDeletionsAndExpiry() = runTest {
        val hr =
            HeartRateRecord(
                Instant.parse("2030-01-10T15:00:00Z"),
                offset,
                Instant.parse("2030-01-10T15:01:00Z"),
                offset,
                listOf(HeartRateRecord.Sample(Instant.parse("2030-01-10T15:00:00Z"), 70)),
                Metadata.autoRecordedWithId("hr", watch)
            )
        client.changes =
            ChangesResponse(listOf(UpsertionChange(hr), DeletionChange("gone")), "next", hasMore = false, changesTokenExpired = false)
        val batch = source.changes("t") as SourceChanges.Batch
        assertThat(batch.measurements.single().sourceId).isEqualTo("hr#0")
        assertThat(batch.deletedSourceIds).containsExactly("gone")
        assertThat(batch.nextToken).isEqualTo("next")

        client.changes = ChangesResponse(emptyList(), "", hasMore = false, changesTokenExpired = true)
        assertThat(source.changes("t")).isEqualTo(SourceChanges.TokenExpired)
    }

    @Test
    fun changesTokenCoversOnlyGrantedTypes() = runTest {
        client.granted =
            setOf(
                HealthPermission.getReadPermission(StepsRecord::class),
                HealthPermission.getReadPermission(ExerciseSessionRecord::class)
            )
        source.changesToken(setOf(MetricId.STEPS, MetricId.HEART_RATE))
        assertThat(client.lastTokenRequest!!.recordTypes).containsExactly(StepsRecord::class, ExerciseSessionRecord::class)
    }

    private fun group(day: LocalDate, steps: Long) = AggregationResultGroupedByPeriod(
        AggregationResult(mapOf(StepsRecord.COUNT_TOTAL.metricKey to steps), emptyMap(), emptySet()),
        day.atStartOfDay(),
        day.plusDays(1).atStartOfDay()
    )

    /** Scripted client. Only the reads the source uses are implemented; every write fails the test. */
    private class FakeClient : HealthConnectClient {
        var granted: Set<String> = METRIC_RECORD_TYPES.keys.map(::readPermission).toSet() + WORKOUT_PERMISSION
        var records: List<Record> = emptyList()
        var pageSize = Int.MAX_VALUE
        var readCalls = 0
        var periodGroups: List<AggregationResultGroupedByPeriod> = emptyList()
        var lastPeriodRequest: AggregateGroupByPeriodRequest? = null
        var lastTokenRequest: ChangesTokenRequest? = null
        var changes = ChangesResponse(emptyList(), "", hasMore = false, changesTokenExpired = false)

        override val permissionController: PermissionController =
            object : PermissionController {
                override suspend fun getGrantedPermissions(): Set<String> = granted

                override suspend fun revokeAllPermissions() = error("not used")
            }

        @Suppress("UNCHECKED_CAST")
        override suspend fun <T : Record> readRecords(request: ReadRecordsRequest<T>): ReadRecordsResponse<T> {
            readCalls++
            val matching = records.filter { request.recordType.isInstance(it) }
            val from = request.pageToken?.toInt() ?: 0
            val page = matching.drop(from).take(pageSize)
            val next = (from + page.size).takeIf { it < matching.size }?.toString()
            return ReadRecordsResponse(page as List<T>, next)
        }

        override suspend fun aggregateGroupByPeriod(request: AggregateGroupByPeriodRequest): List<AggregationResultGroupedByPeriod> {
            lastPeriodRequest = request
            return periodGroups
        }

        override suspend fun getChangesToken(request: ChangesTokenRequest): String {
            lastTokenRequest = request
            return "t"
        }

        override suspend fun getChanges(changesToken: String): ChangesResponse = changes

        override suspend fun insertRecords(records: List<Record>): InsertRecordsResponse = error("writes are not allowed")

        override suspend fun updateRecords(records: List<Record>) = error("writes are not allowed")

        override suspend fun deleteRecords(recordType: KClass<out Record>, recordIdsList: List<String>, clientRecordIdsList: List<String>) =
            error("writes are not allowed")

        override suspend fun deleteRecords(recordType: KClass<out Record>, timeRangeFilter: TimeRangeFilter) =
            error("writes are not allowed")

        override suspend fun <T : Record> readRecord(recordType: KClass<T>, recordId: String): ReadRecordResponse<T> = error("not used")

        var aggregateValues: Map<String, Long> = emptyMap()
        var aggregateDoubles: Map<String, Double> = emptyMap()

        /** Returns only the scripted values the request asked for, as Health Connect does. */
        override suspend fun aggregate(request: AggregateRequest): AggregationResult {
            @Suppress("UNCHECKED_CAST")
            val asked =
                (
                    AggregateRequest::class.java.getDeclaredField("metrics").apply {
                        isAccessible = true
                    }.get(request) as Set<AggregateMetric<*>>
                    )
                    .map { it.metricKey }
                    .toSet()
            return AggregationResult(aggregateValues.filterKeys { it in asked }, aggregateDoubles.filterKeys { it in asked }, emptySet())
        }

        override suspend fun aggregateGroupByDuration(request: AggregateGroupByDurationRequest): List<AggregationResultGroupedByDuration> =
            error("not used")
    }
}
