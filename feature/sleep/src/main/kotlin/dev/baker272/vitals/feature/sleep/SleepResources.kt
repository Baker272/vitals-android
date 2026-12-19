package dev.baker272.vitals.feature.sleep

import dev.baker272.vitals.core.charts.SleepLane
import dev.baker272.vitals.core.designsystem.component.MetricStatus
import dev.baker272.vitals.domain.insights.DriftStatus

internal fun SleepRange.labelRes() = when (this) {
    SleepRange.WEEK -> R.string.range_week
    SleepRange.MONTH -> R.string.range_month
}

internal fun SleepLane.labelRes() = when (this) {
    SleepLane.AWAKE -> R.string.stage_awake
    SleepLane.REM -> R.string.stage_rem
    SleepLane.LIGHT -> R.string.stage_light
    SleepLane.DEEP -> R.string.stage_deep
    SleepLane.ASLEEP -> R.string.headline_asleep
}

internal fun DriftStatus.toPill() = when (this) {
    DriftStatus.STEADY -> MetricStatus.InRange
    DriftStatus.ABOVE -> MetricStatus.AboveUsual
    DriftStatus.BELOW -> MetricStatus.BelowUsual
    DriftStatus.LEARNING -> MetricStatus.NoBaseline
}
