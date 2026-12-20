package dev.baker272.vitals.feature.workouts

import dev.baker272.vitals.core.charts.HeartRateTrace
import dev.baker272.vitals.core.charts.ZoneBreakdown
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.common.pace
import dev.baker272.vitals.core.common.speed
import dev.baker272.vitals.core.model.HeartRateBands
import dev.baker272.vitals.core.model.HeartRateBucket
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.Duration
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToLong

/** Builds [WorkoutsUiState] from cached workouts. Pure, so every rule is unit tested. */
internal class WorkoutsBuilder(private val today: LocalDate, private val text: ValueText, private val locale: Locale) {
    /**
     * @param workouts newest first, as the repository returns them.
     * @param selectedId the workout the owner opened, or null.
     * @param heartRate readings for the workout shown in the detail pane.
     * @param maxHeartRate the owner's max heart rate when they have set one, which turns bands into zones.
     */
    @Suppress("LongParameterList")
    fun build(
        workouts: List<WorkoutSession>,
        selectedId: String?,
        updatedText: String,
        allowed: Boolean = true,
        heartRate: List<WorkoutHeartRatePoint> = emptyList(),
        maxHeartRate: Double? = null
    ): WorkoutsUiState {
        if (!allowed || workouts.isEmpty()) return if (allowed) WorkoutsUiState.Empty else WorkoutsUiState.NotPermitted
        val chosen = workouts.firstOrNull { it.sourceId == selectedId }
        return WorkoutsUiState.Ready(
            days = workouts.groupBy { it.start.localDate }.map { (date, list) -> day(date, list) },
            selected = detail(chosen ?: workouts.first(), workouts).copy(heartRate = heartRate(heartRate, maxHeartRate)),
            detailOpen = chosen != null,
            updatedText = updatedText
        )
    }

    private fun day(date: LocalDate, list: List<WorkoutSession>): WorkoutDay {
        val label =
            when (date) {
                today -> DayLabel.TODAY
                today.minusDays(1) -> DayLabel.YESTERDAY
                else -> DayLabel.DATE
            }
        return WorkoutDay(label, TimeText.day(date, locale), list.map(::row))
    }

    private fun row(workout: WorkoutSession) = WorkoutRow(
        id = workout.sourceId,
        category = workout.category,
        title = workout.title,
        startedAt = TimeText.timeOfDay(workout.start.instant, workout.start.zoneOffset, locale),
        duration = TimeText.duration(workout.duration),
        distance = workout.distanceMeters?.let { text.format(MetricUnit.METERS, it).text }
    )

    private fun detail(workout: WorkoutSession, all: List<WorkoutSession>): WorkoutDetail {
        val start = TimeText.timeOfDay(workout.start.instant, workout.start.zoneOffset, locale)
        val end = TimeText.timeOfDay(workout.end.instant, workout.end.zoneOffset, locale)
        val stats = listOfNotNull(
            workout.distanceMeters?.let { WorkoutStat(WorkoutStatKind.DISTANCE, text.format(MetricUnit.METERS, it).text) },
            paceOrSpeed(workout),
            workout.activeKilocalories?.let { WorkoutStat(WorkoutStatKind.ACTIVE_CALORIES, text.format(MetricUnit.KILOCALORIES, it).text) },
            workout.averageHeartRate?.let {
                WorkoutStat(WorkoutStatKind.AVERAGE_HEART_RATE, text.format(MetricUnit.BEATS_PER_MINUTE, it).text)
            },
            workout.maxHeartRate?.let { WorkoutStat(WorkoutStatKind.MAX_HEART_RATE, text.format(MetricUnit.BEATS_PER_MINUTE, it).text) }
        )
        return WorkoutDetail(
            id = workout.sourceId,
            category = workout.category,
            title = workout.title,
            dayText = TimeText.day(workout.start.localDate, locale),
            timeRange = "$start to $end",
            duration = TimeText.duration(workout.duration),
            stats = stats,
            comparison = comparison(workout, all),
            source = OriginText.describe(workout.origin)
        )
    }

    /** The line and bands for [points], or null when there are fewer than two readings to draw. */
    private fun heartRate(points: List<WorkoutHeartRatePoint>, maxHeartRate: Double?): WorkoutHeartRate? {
        val trace = HeartRateTrace.of(points)
        if (points.size < MIN_HEART_RATE_POINTS || trace.isEmpty) return null
        val buckets = points.filter { it.bpm.isFinite() && it.bpm > 0.0 }.map {
            HeartRateBucket(lowBpm = (floor(it.bpm / BUCKET_BPM) * BUCKET_BPM).toInt(), seconds = STEP_SECONDS)
        }
        val bands = HeartRateBands.split(buckets, maxHeartRate)
        return WorkoutHeartRate(trace, ZoneBreakdown.fromBands(bands), byZones = bands.any { it.zone != null })
    }

    /** Pace for walking, running and hiking, speed for cycling, and nothing for anything else or without a distance. */
    private fun paceOrSpeed(workout: WorkoutSession): WorkoutStat? {
        val meters = workout.distanceMeters?.takeIf { it > 0.0 } ?: return null
        val metersPerSecond = meters / workout.duration.seconds.coerceAtLeast(1)
        return when (workout.category) {
            WorkoutCategory.WALKING, WorkoutCategory.RUNNING, WorkoutCategory.HIKING ->
                WorkoutStat(WorkoutStatKind.PACE, text.pace(metersPerSecond).text)

            WorkoutCategory.CYCLING -> WorkoutStat(WorkoutStatKind.SPEED, text.speed(metersPerSecond).text)

            else -> null
        }
    }

    /**
     * Duration against the average of the other workouts of the same category, or null with fewer than [MIN_OTHERS] of them.
     * Within a tenth of the average, and at least [SIMILAR_FLOOR_SECONDS], counts as similar.
     */
    private fun comparison(workout: WorkoutSession, all: List<WorkoutSession>): WorkoutComparison? {
        val others = all.filter { it.category == workout.category && it.sourceId != workout.sourceId }
        if (others.size < MIN_OTHERS) return null
        val average = others.map { it.duration.seconds }.average()
        val difference = workout.duration.seconds - average
        val similar = abs(difference) < max(SIMILAR_FLOOR_SECONDS.toDouble(), average * SIMILAR_SHARE)
        val usual = TimeText.duration(Duration.ofSeconds(average.roundToLong()))
        return when {
            similar -> WorkoutComparison(ComparisonDirection.SIMILAR, "", usual)

            else -> WorkoutComparison(
                if (difference > 0) ComparisonDirection.LONGER else ComparisonDirection.SHORTER,
                TimeText.duration(Duration.ofSeconds(abs(difference).roundToLong())),
                usual
            )
        }
    }

    private companion object {
        const val MIN_OTHERS = 3
        const val MIN_HEART_RATE_POINTS = 2
        const val BUCKET_BPM = 5
        const val STEP_SECONDS = 10L
        const val SIMILAR_FLOOR_SECONDS = 120
        const val SIMILAR_SHARE = 0.1
    }
}
