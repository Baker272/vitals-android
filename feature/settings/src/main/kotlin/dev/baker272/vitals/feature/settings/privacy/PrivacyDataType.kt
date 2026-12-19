package dev.baker272.vitals.feature.settings.privacy

import androidx.annotation.StringRes
import dev.baker272.vitals.feature.settings.R

/** One kind of Health Connect data the app reads, with the plain-language reason it is read. */
data class PrivacyDataType(val key: String, @StringRes val titleRes: Int, @StringRes val whyRes: Int)

/**
 * Every Health Connect read of v0.1, in display order. Must match the app manifest and `V01_READ_PERMISSIONS`;
 * a test in `:app` pins the count. Add an entry here in the same change that adds a permission.
 */
val V01_PRIVACY_DATA_TYPES: List<PrivacyDataType> =
    listOf(
        PrivacyDataType("steps", R.string.privacy_steps_title, R.string.privacy_steps_why),
        PrivacyDataType("distance", R.string.privacy_distance_title, R.string.privacy_distance_why),
        PrivacyDataType("heart_rate", R.string.privacy_heart_rate_title, R.string.privacy_heart_rate_why),
        PrivacyDataType("oxygen_saturation", R.string.privacy_oxygen_title, R.string.privacy_oxygen_why),
        PrivacyDataType("sleep", R.string.privacy_sleep_title, R.string.privacy_sleep_why),
        PrivacyDataType("weight", R.string.privacy_weight_title, R.string.privacy_weight_why),
        PrivacyDataType("exercise", R.string.privacy_exercise_title, R.string.privacy_exercise_why)
    )
