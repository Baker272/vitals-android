package dev.baker272.vitals.feature.today

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.baker272.vitals.core.designsystem.component.MetricStatus
import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.model.WorkoutCategory

internal fun TodayCardId.titleRes() = when (this) {
    TodayCardId.STEPS -> R.string.card_steps
    TodayCardId.DISTANCE -> R.string.card_distance
    TodayCardId.ACTIVE_MINUTES -> R.string.card_active_minutes
    TodayCardId.HEART_RATE -> R.string.card_heart_rate
    TodayCardId.BLOOD_OXYGEN -> R.string.card_blood_oxygen
    TodayCardId.SLEEP -> R.string.card_sleep
    TodayCardId.WEIGHT -> R.string.card_weight
    TodayCardId.WORKOUTS -> R.string.card_workouts
    TodayCardId.ENERGY_SCORE -> R.string.card_energy_score
    TodayCardId.SLEEP_SCORE -> R.string.card_sleep_score
    TodayCardId.SKIN_TEMPERATURE -> R.string.card_skin_temperature
    TodayCardId.ACTIVE_TIME -> R.string.card_active_time
    TodayCardId.FLOORS_CLIMBED -> R.string.card_floors_climbed
}

internal fun TodayCardId.infoRes() = when (this) {
    TodayCardId.STEPS -> R.string.info_steps
    TodayCardId.DISTANCE -> R.string.info_distance
    TodayCardId.ACTIVE_MINUTES -> R.string.info_active_minutes
    TodayCardId.HEART_RATE -> R.string.info_heart_rate
    TodayCardId.BLOOD_OXYGEN -> R.string.info_blood_oxygen
    TodayCardId.SLEEP -> R.string.info_sleep
    TodayCardId.WEIGHT -> R.string.info_weight
    TodayCardId.WORKOUTS -> R.string.info_workouts
    TodayCardId.ENERGY_SCORE -> R.string.info_energy_score
    TodayCardId.SLEEP_SCORE -> R.string.info_sleep_score
    TodayCardId.SKIN_TEMPERATURE -> R.string.info_skin_temperature
    TodayCardId.ACTIVE_TIME -> R.string.info_active_time
    TodayCardId.FLOORS_CLIMBED -> R.string.info_floors_climbed
}

internal fun DriftKind.labelRes() = when (this) {
    DriftKind.STEADY -> R.string.drift_steady
    DriftKind.ABOVE -> R.string.drift_above
    DriftKind.BELOW -> R.string.drift_below
    DriftKind.LEARNING -> R.string.drift_learning
}

internal fun WorkoutCategory.labelRes() = when (this) {
    WorkoutCategory.WALKING -> R.string.workout_walking
    WorkoutCategory.RUNNING -> R.string.workout_running
    WorkoutCategory.CYCLING -> R.string.workout_cycling
    WorkoutCategory.SWIMMING -> R.string.workout_swimming
    WorkoutCategory.HIKING -> R.string.workout_hiking
    WorkoutCategory.STRENGTH -> R.string.workout_strength
    WorkoutCategory.YOGA_AND_STRETCHING -> R.string.workout_yoga
    WorkoutCategory.ELLIPTICAL_AND_ROWING -> R.string.workout_elliptical_rowing
    WorkoutCategory.SPORTS -> R.string.workout_sports
    WorkoutCategory.OTHER -> R.string.workout_other
}

@Composable
internal fun detailText(detail: CardDetail): String = when (detail) {
    CardDetail.SoFarToday -> stringResource(R.string.detail_so_far_today)
    is CardDetail.HeartRateRange -> stringResource(R.string.detail_heart_rate_range, detail.latestAt, detail.low, detail.high)
    is CardDetail.RecordedOn -> stringResource(R.string.detail_recorded_on, detail.day)
    is CardDetail.DifferenceFromUsual -> stringResource(R.string.detail_difference_from_usual, detail.day)
    is CardDetail.WokeAt -> stringResource(R.string.detail_woke_at, detail.time)
    is CardDetail.AcrossWorkouts -> pluralStringResource(R.plurals.detail_across_workouts, detail.count, detail.count)
    CardDetail.NoWorkoutsToday -> stringResource(R.string.detail_no_workouts_today)
}

@Composable
internal fun workoutLineText(line: WorkoutLine): String =
    stringResource(R.string.workout_line, line.title ?: stringResource(line.category.labelRes()), line.duration, line.startedAt)

/** One sentence for TalkBack that covers the whole card, so each card is read as a unit. */
@Composable
internal fun cardSummary(card: TodayCard, title: String): String {
    val body =
        when (val content = card.content) {
            is CardContent.Value -> listOfNotNull(content.value.spoken, content.detail?.let { detailText(it) })
            is CardContent.Workouts -> content.lines.map { workoutLineText(it) }
            CardContent.NoData -> listOf(stringResource(card.id.emptyRes()))
            CardContent.PermissionMissing -> listOf(stringResource(R.string.permission_missing))
            CardContent.Unavailable -> listOf(stringResource(R.string.unavailable))
        }
    val drift = card.drift?.let { stringResource(it.kind.labelRes()) }
    return (listOf(title) + body + listOfNotNull(drift)).joinToString(". ")
}

internal fun TodayCardId.emptyRes() = when (this) {
    TodayCardId.WORKOUTS -> R.string.empty_workouts
    TodayCardId.SKIN_TEMPERATURE -> R.string.empty_skin_temperature
    else -> R.string.empty_generic
}

internal fun DriftKind.toStatus() = when (this) {
    DriftKind.STEADY -> MetricStatus.InRange
    DriftKind.ABOVE -> MetricStatus.AboveUsual
    DriftKind.BELOW -> MetricStatus.BelowUsual
    DriftKind.LEARNING -> MetricStatus.NoBaseline
}

/** The hue this card's metric keeps across the app. */
internal fun TodayCardId.hue(): MetricHue = when (this) {
    TodayCardId.STEPS, TodayCardId.ACTIVE_MINUTES, TodayCardId.ACTIVE_TIME, TodayCardId.FLOORS_CLIMBED -> MetricHue.STEPS
    TodayCardId.DISTANCE -> MetricHue.DISTANCE
    TodayCardId.HEART_RATE -> MetricHue.HEART_RATE
    TodayCardId.BLOOD_OXYGEN -> MetricHue.BLOOD_OXYGEN
    TodayCardId.SLEEP, TodayCardId.SLEEP_SCORE -> MetricHue.SLEEP
    TodayCardId.ENERGY_SCORE, TodayCardId.SKIN_TEMPERATURE -> MetricHue.HEART_RATE
    TodayCardId.WEIGHT -> MetricHue.WEIGHT
    TodayCardId.WORKOUTS -> MetricHue.WORKOUTS
}
