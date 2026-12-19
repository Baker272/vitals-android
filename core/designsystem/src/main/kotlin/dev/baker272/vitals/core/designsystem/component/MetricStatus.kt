package dev.baker272.vitals.core.designsystem.component

/** Where a value sits against the owner's usual range. Neutral by design: drift is never styled as an alarm. */
enum class MetricStatus { InRange, AboveUsual, BelowUsual, NoBaseline }
