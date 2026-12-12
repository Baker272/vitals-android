package dev.baker272.vitals.data.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.WorkoutSession

/**
 * Fills a workout's distance, active calories and average and maximum heart rate from Health Connect aggregates over the
 * session window, because exercise records rarely carry them. Values a record already has are kept. Only granted metrics
 * are asked for, so a missing permission leaves that total null instead of failing.
 */
internal class WorkoutAggregates(private val client: () -> HealthConnectClient) {
    /** Returns [workouts] with missing totals filled, one aggregate call per workout. */
    suspend fun fill(workouts: List<WorkoutSession>, granted: Set<MetricId>): List<WorkoutSession> {
        val metrics = buildSet<AggregateMetric<*>> {
            if (MetricId.DISTANCE in granted) add(DistanceRecord.DISTANCE_TOTAL)
            if (MetricId.ACTIVE_CALORIES in granted) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (MetricId.HEART_RATE in granted) {
                add(HeartRateRecord.BPM_AVG)
                add(HeartRateRecord.BPM_MAX)
            }
        }
        if (metrics.isEmpty()) return workouts
        return workouts.map { workout ->
            val result =
                client().aggregate(AggregateRequest(metrics, TimeRangeFilter.between(workout.start.instant, workout.end.instant)))
            workout.copy(
                distanceMeters = workout.distanceMeters ?: result[DistanceRecord.DISTANCE_TOTAL]?.inMeters,
                activeKilocalories =
                    workout.activeKilocalories ?: result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories,
                averageHeartRate = workout.averageHeartRate ?: result[HeartRateRecord.BPM_AVG]?.toDouble(),
                maxHeartRate = workout.maxHeartRate ?: result[HeartRateRecord.BPM_MAX]?.toDouble()
            )
        }
    }
}
