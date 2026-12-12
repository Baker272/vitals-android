package dev.baker272.vitals.domain.insights

import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.MetricDescriptor
import dev.baker272.vitals.core.model.ReadingCadence
import dev.baker272.vitals.core.model.TypicalRangePolicy
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Which side of the usual range a metric has moved to. */
enum class DriftDirection {
    ABOVE,
    BELOW
}

/**
 * Where a metric stands against its own usual range. This drives the badge on Today and metric detail.
 *
 * States describe, never judge: there is no "good" or "bad" direction here.
 */
sealed interface DriftState {
    /** The metric has no usual range, for example raw heart rate. */
    data object NoTypicalRange : DriftState

    /** Too few days have data to build a baseline yet. */
    data class NotEnoughHistory(val sampleDays: Int, val requiredDays: Int) : DriftState

    /** The last reading is too old to say anything about now. */
    data class NoRecentData(val lastReading: LocalDate) : DriftState

    /** The most recent readings sit within the usual range, or have not been outside it long enough to count. */
    data class Steady(val baseline: Baseline, val lastReading: LocalDate, val lastValue: Double) : DriftState

    /**
     * Readings have been on one side of the usual range for long enough to report it.
     *
     * @property since first day of the run of readings that started the drift.
     * @property readingsInDirection readings on the [direction] side since [since]. Readings inside the range in
     *   between are not counted.
     * @property baseline the usual range the latest reading was judged against.
     */
    data class Drifting(
        val direction: DriftDirection,
        val baseline: Baseline,
        val since: LocalDate,
        val readingsInDirection: Int,
        val lastReading: LocalDate,
        val lastValue: Double
    ) : DriftState
}

/**
 * Hysteresis settings for drift, so a single unusual day does not flip the badge.
 *
 * @property enterAfterReadings consecutive readings on one side of the range needed to report drift.
 * @property exitAfterReadings consecutive readings not on that side needed to return to steady.
 * @property maxGapDays most days in a row without a reading that still keep a run going. A longer gap starts over,
 *   and a last reading older than this gives [DriftState.NoRecentData].
 */
data class DriftPolicy(val enterAfterReadings: Int, val exitAfterReadings: Int, val maxGapDays: Int) {
    init {
        require(enterAfterReadings >= 1) { "enterAfterReadings must be at least 1" }
        require(exitAfterReadings >= 1) { "exitAfterReadings must be at least 1" }
        require(maxGapDays >= 0) { "maxGapDays must not be negative" }
    }

    /** Default policies per [ReadingCadence]. */
    companion object {
        /** Three days outside to report, two days back to clear, and up to two days off the watch. */
        val DAILY = DriftPolicy(enterAfterReadings = 3, exitAfterReadings = 2, maxGapDays = 2)

        /** Two readings outside to report, one back to clear, and up to two weeks between readings. */
        val OCCASIONAL = DriftPolicy(enterAfterReadings = 2, exitAfterReadings = 1, maxGapDays = 14)

        /** The default policy for [cadence]. */
        fun forCadence(cadence: ReadingCadence): DriftPolicy = when (cadence) {
            ReadingCadence.DAILY -> DAILY
            ReadingCadence.OCCASIONAL -> OCCASIONAL
        }
    }
}

/**
 * Classifies a daily series as steady or drifting.
 *
 * The series is walked oldest first. Each day with a reading is judged against the baseline from the days before it,
 * so a drift never hides inside its own baseline on the day it starts.
 *
 * Once a drift is reported, later readings are judged against the baseline from before the drift began. Without this,
 * the drift's own days would fill the top or bottom tenth of a rolling window within a few days and hide it. After
 * the drift has lasted a full baseline window, readings are judged against the rolling baseline again, which by then
 * is made of the new level: a lasting change becomes the new usual range and the badge returns to steady.
 */
object DriftClassifier {
    /**
     * The last local day that holds a complete value. Totals such as steps are still growing today, so they are
     * judged up to yesterday. Every other aggregation is judged up to [today].
     */
    fun lastCompleteDay(descriptor: MetricDescriptor, today: LocalDate): LocalDate =
        if (descriptor.aggregation == AggregationKind.SUM) today.minusDays(1) else today

    /**
     * Drift state of [series] as of [asOf], ignoring any days after it.
     *
     * @param policy hysteresis settings; defaults to the policy for the descriptor's cadence.
     */
    fun classify(series: DailySeries, descriptor: MetricDescriptor, asOf: LocalDate, policy: DriftPolicy? = null): DriftState {
        require(series.metric == descriptor.id) { "series and descriptor must be for the same metric" }
        val rangePolicy = descriptor.typicalRange as? TypicalRangePolicy.PersonalBaseline ?: return DriftState.NoTypicalRange
        val drift = policy ?: DriftPolicy.forCadence(rangePolicy.cadence)

        val tracker = Tracker(drift)
        var last: Evaluation? = null
        val readings = series.days.asSequence().takeWhile { it.date <= asOf }.filterIsInstance<DailyValue.Present>()
        for (day in readings) {
            val previous = last
            if (previous != null && missingDaysBetween(previous.reading.date, day.date) > drift.maxGapDays) tracker.reset()
            val result = BaselineCalculator.baselineFor(series, rangePolicy, judgeAgainst(tracker.activeSince, day.date, rangePolicy))
            when (result) {
                is BaselineResult.NotEnoughData -> tracker.reset()
                is BaselineResult.Available -> tracker.observe(day.date, positionOf(day.value, result.baseline))
            }
            last = Evaluation(day, result)
        }

        return when {
            last == null -> DriftState.NotEnoughHistory(sampleDays = 0, requiredDays = rangePolicy.minimumDays)
            ChronoUnit.DAYS.between(last.reading.date, asOf) > drift.maxGapDays -> DriftState.NoRecentData(last.reading.date)
            else -> tracker.stateFor(last)
        }
    }

    /** The day whose baseline judges [day]: the drift's first day while a drift is younger than the window. */
    private fun judgeAgainst(activeSince: LocalDate?, day: LocalDate, policy: TypicalRangePolicy.PersonalBaseline): LocalDate =
        if (activeSince != null && ChronoUnit.DAYS.between(activeSince, day) < policy.windowDays) activeSince else day

    private fun positionOf(value: Double, baseline: Baseline): DriftDirection? = when {
        value > baseline.high -> DriftDirection.ABOVE
        value < baseline.low -> DriftDirection.BELOW
        else -> null
    }

    /** Days with no reading strictly between two reading days. */
    private fun missingDaysBetween(earlier: LocalDate, later: LocalDate): Long = ChronoUnit.DAYS.between(earlier, later) - 1

    private class Evaluation(val reading: DailyValue.Present, val result: BaselineResult)

    /** A run of consecutive readings on one side of the range. */
    private class Run {
        var length = 0
            private set
        var start: LocalDate = LocalDate.MIN
            private set

        fun extend(date: LocalDate) {
            if (length == 0) start = date
            length++
        }

        fun reset() {
            length = 0
        }
    }

    /** A drift that has been reported and not yet cleared. */
    private class Active(val direction: DriftDirection, val since: LocalDate, var readings: Int)

    /** The hysteresis state machine. */
    private class Tracker(private val policy: DriftPolicy) {
        private val runs = DriftDirection.entries.associateWith { Run() }
        private val readingsAway = DriftDirection.entries.associateWithTo(mutableMapOf()) { 0 }
        private var active: Active? = null

        /** First day of the reported drift, or null when steady. */
        val activeSince: LocalDate? get() = active?.since

        /** Forgets everything, after a long gap or when the baseline lapses. */
        fun reset() {
            runs.values.forEach(Run::reset)
            readingsAway.keys.forEach { readingsAway[it] = 0 }
            active = null
        }

        fun observe(date: LocalDate, position: DriftDirection?) {
            for (side in DriftDirection.entries) {
                if (position == side) {
                    runs.getValue(side).extend(date)
                    readingsAway[side] = 0
                } else {
                    runs.getValue(side).reset()
                    readingsAway[side] = readingsAway.getValue(side) + 1
                }
            }
            val current = active
            val entering =
                DriftDirection.entries.firstOrNull { it != current?.direction && runs.getValue(it).length >= policy.enterAfterReadings }
            when {
                entering != null -> {
                    val run = runs.getValue(entering)
                    active = Active(entering, run.start, run.length)
                }

                current == null -> Unit

                readingsAway.getValue(current.direction) >= policy.exitAfterReadings -> active = null

                position == current.direction -> current.readings++
            }
        }

        fun stateFor(last: Evaluation): DriftState = when (val result = last.result) {
            is BaselineResult.NotEnoughData -> DriftState.NotEnoughHistory(result.sampleDays, result.requiredDays)

            is BaselineResult.Available -> {
                val current = active
                if (current == null) {
                    DriftState.Steady(result.baseline, last.reading.date, last.reading.value)
                } else {
                    DriftState.Drifting(
                        direction = current.direction,
                        baseline = result.baseline,
                        since = current.since,
                        readingsInDirection = current.readings,
                        lastReading = last.reading.date,
                        lastValue = last.reading.value
                    )
                }
            }
        }
    }
}
