package dev.baker272.vitals.feature.workouts

import dev.baker272.vitals.core.model.WorkoutCategory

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

internal fun WorkoutStatKind.labelRes() = when (this) {
    WorkoutStatKind.DISTANCE -> R.string.stat_distance
    WorkoutStatKind.ACTIVE_CALORIES -> R.string.stat_active_calories
    WorkoutStatKind.AVERAGE_HEART_RATE -> R.string.stat_average_heart_rate
    WorkoutStatKind.MAX_HEART_RATE -> R.string.stat_max_heart_rate
}

internal fun DayLabel.labelRes() = when (this) {
    DayLabel.TODAY -> R.string.day_today
    DayLabel.YESTERDAY -> R.string.day_yesterday
    DayLabel.DATE -> null
}
