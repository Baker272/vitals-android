package dev.baker272.vitals.feature.metric

import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.model.MetricId

/** The hue this metric keeps across the app. Metrics without their own hue use the steps hue. */
internal fun MetricId.hue(): MetricHue = when (this) {
    MetricId.DISTANCE -> MetricHue.DISTANCE
    MetricId.HEART_RATE -> MetricHue.HEART_RATE
    MetricId.OXYGEN_SATURATION -> MetricHue.BLOOD_OXYGEN
    MetricId.WEIGHT -> MetricHue.WEIGHT
    MetricId.SLEEP_DURATION -> MetricHue.SLEEP
    else -> MetricHue.STEPS
}
