package dev.baker272.vitals.feature.workouts

import dev.baker272.vitals.core.designsystem.component.WorkoutGlyph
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

/** The shared design system glyph for this kind of workout. */
internal fun WorkoutCategory.glyph() = when (this) {
    WorkoutCategory.WALKING -> WorkoutGlyph.WALKING
    WorkoutCategory.RUNNING -> WorkoutGlyph.RUNNING
    WorkoutCategory.CYCLING -> WorkoutGlyph.CYCLING
    WorkoutCategory.SWIMMING -> WorkoutGlyph.SWIMMING
    WorkoutCategory.HIKING -> WorkoutGlyph.HIKING
    WorkoutCategory.STRENGTH -> WorkoutGlyph.STRENGTH
    WorkoutCategory.YOGA_AND_STRETCHING -> WorkoutGlyph.YOGA_AND_STRETCHING
    WorkoutCategory.ELLIPTICAL_AND_ROWING -> WorkoutGlyph.ELLIPTICAL_AND_ROWING
    WorkoutCategory.SPORTS -> WorkoutGlyph.SPORTS
    WorkoutCategory.OTHER -> WorkoutGlyph.OTHER
}

/** The plural noun used in "your other walks". */
internal fun WorkoutCategory.pluralRes() = when (this) {
    WorkoutCategory.WALKING -> R.string.plural_walking
    WorkoutCategory.RUNNING -> R.string.plural_running
    WorkoutCategory.CYCLING -> R.string.plural_cycling
    WorkoutCategory.SWIMMING -> R.string.plural_swimming
    WorkoutCategory.HIKING -> R.string.plural_hiking
    WorkoutCategory.STRENGTH -> R.string.plural_strength
    WorkoutCategory.YOGA_AND_STRETCHING -> R.string.plural_yoga
    WorkoutCategory.ELLIPTICAL_AND_ROWING -> R.string.plural_elliptical_rowing
    WorkoutCategory.SPORTS -> R.string.plural_sports
    WorkoutCategory.OTHER -> R.string.plural_other
}

internal fun WorkoutStatKind.labelRes() = when (this) {
    WorkoutStatKind.DISTANCE -> R.string.stat_distance
    WorkoutStatKind.PACE -> R.string.stat_pace
    WorkoutStatKind.SPEED -> R.string.stat_speed
    WorkoutStatKind.ACTIVE_CALORIES -> R.string.stat_active_calories
    WorkoutStatKind.AVERAGE_HEART_RATE -> R.string.stat_average_heart_rate
    WorkoutStatKind.MAX_HEART_RATE -> R.string.stat_max_heart_rate
}

internal fun DayLabel.labelRes() = when (this) {
    DayLabel.TODAY -> R.string.day_today
    DayLabel.YESTERDAY -> R.string.day_yesterday
    DayLabel.DATE -> null
}
