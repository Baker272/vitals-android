package dev.baker272.vitals.data.healthconnect

import android.content.Intent
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import dev.baker272.vitals.core.model.MetricId

/**
 * Health Connect read permissions requested in v0.1, matching the Today screen: steps, distance, heart rate (current and
 * range), blood oxygen, last night's sleep, latest weight and today's workouts. Resting heart rate is left out because the
 * owner's data audit found no records in Health Connect; it returns with the Samsung tier.
 *
 * Active minutes are derived from exercise session durations, so they need no permission beyond [ExerciseSessionRecord]'s.
 * No history, background, route or write permission is requested. Every entry must also be declared in the app manifest
 * and allowed in `scripts/check-permissions.sh`.
 */
val V01_READ_PERMISSIONS: Set<String> =
    listOf(MetricId.STEPS, MetricId.DISTANCE, MetricId.HEART_RATE, MetricId.OXYGEN_SATURATION, MetricId.SLEEP_DURATION, MetricId.WEIGHT)
        .map(::readPermission)
        .toSet() + HealthPermission.getReadPermission(ExerciseSessionRecord::class)

/** Intent action Health Connect sends when the owner taps the privacy policy link on its permission screen. */
const val ACTION_SHOW_PERMISSIONS_RATIONALE: String = "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"

/** Intent action of the Android 14+ permission usage entry point. */
const val ACTION_VIEW_PERMISSION_USAGE: String = Intent.ACTION_VIEW_PERMISSION_USAGE

/**
 * True when [intent] came from Health Connect's privacy policy link, on any Android version. The app routes these to the
 * in-app privacy screen.
 */
fun isPermissionRationaleIntent(intent: Intent?): Boolean =
    intent?.action == ACTION_SHOW_PERMISSIONS_RATIONALE || intent?.action == ACTION_VIEW_PERMISSION_USAGE
