package dev.baker272.vitals.domain.insights

import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.MetricDescriptor
import dev.baker272.vitals.core.model.TypicalRangePolicy
import java.time.LocalDate

/** Where a metric stands against its own usual range, in the four states a screen can show. */
enum class DriftStatus {
    STEADY,
    ABOVE,
    BELOW,

    /** Too few days of data to build a usual range. */
    LEARNING
}

/**
 * What Today and metric detail need to draw a badge and explain it.
 *
 * @property baseline the usual range, or null while [DriftStatus.LEARNING].
 * @property windowDays length of the window the usual range is built from.
 */
data class DriftSummary(val status: DriftStatus, val baseline: Baseline?, val windowDays: Int)

/** Turns [DriftClassifier] output into a [DriftSummary] so every screen reads drift the same way. */
object DriftSummaries {
    /**
     * Summary of [series] as of the last complete day before or on [today], or null when there is nothing to say: the metric has
     * no usual range, or its last reading is too old.
     */
    fun of(series: DailySeries, descriptor: MetricDescriptor, today: LocalDate): DriftSummary? {
        val policy = descriptor.typicalRange as? TypicalRangePolicy.PersonalBaseline ?: return null
        return when (val state = DriftClassifier.classify(series, descriptor, DriftClassifier.lastCompleteDay(descriptor, today))) {
            is DriftState.Steady -> DriftSummary(DriftStatus.STEADY, state.baseline, policy.windowDays)

            is DriftState.Drifting -> {
                val status = if (state.direction == DriftDirection.ABOVE) DriftStatus.ABOVE else DriftStatus.BELOW
                DriftSummary(status, state.baseline, policy.windowDays)
            }

            is DriftState.NotEnoughHistory -> DriftSummary(DriftStatus.LEARNING, null, policy.windowDays)

            DriftState.NoTypicalRange, is DriftState.NoRecentData -> null
        }
    }
}
