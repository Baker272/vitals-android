package dev.baker272.vitals.feature.workouts

import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.LocalDate
import java.util.Locale

/** Builds [WorkoutsUiState] from cached workouts. Pure, so every rule is unit tested. */
internal class WorkoutsBuilder(private val today: LocalDate, private val text: ValueText, private val locale: Locale) {
    /**
     * @param workouts newest first, as the repository returns them.
     * @param selectedId the workout the owner opened, or null.
     */
    fun build(workouts: List<WorkoutSession>, selectedId: String?, updatedText: String, allowed: Boolean = true): WorkoutsUiState {
        if (!allowed || workouts.isEmpty()) return if (allowed) WorkoutsUiState.Empty else WorkoutsUiState.NotPermitted
        val chosen = workouts.firstOrNull { it.sourceId == selectedId }
        return WorkoutsUiState.Ready(
            days = workouts.groupBy { it.start.localDate }.map { (date, list) -> day(date, list) },
            selected = detail(chosen ?: workouts.first()),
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

    private fun detail(workout: WorkoutSession): WorkoutDetail {
        val start = TimeText.timeOfDay(workout.start.instant, workout.start.zoneOffset, locale)
        val end = TimeText.timeOfDay(workout.end.instant, workout.end.zoneOffset, locale)
        val stats = listOfNotNull(
            workout.distanceMeters?.let { WorkoutStat(WorkoutStatKind.DISTANCE, text.format(MetricUnit.METERS, it).text) },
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
            source = OriginText.describe(workout.origin)
        )
    }
}
