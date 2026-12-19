package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStageType
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A row on the sleep timeline. Declared top to bottom in the order they are drawn. */
enum class SleepLane(val label: String, val spoken: String, val asleep: Boolean) {
    AWAKE("Awake", "awake", false),
    REM("REM", "REM", true),
    LIGHT("Light", "light", true),
    DEEP("Deep", "deep", true),

    /** Used when the source reports sleep without telling the stages apart. */
    ASLEEP("Asleep", "asleep", true)
}

/** One stretch of a stage, positioned as fractions of the session, from 0.0 (fell asleep) to 1.0 (woke up). */
data class SleepBar(val lane: SleepLane, val startFraction: Float, val endFraction: Float)

/**
 * Layout of one sleep session for [SleepStageTimeline]: which lanes appear, where each stretch sits, and how long each
 * lane lasted. Pure Kotlin so it is unit tested without a screen.
 */
data class SleepTimeline(
    val start: RecordTime,
    val end: RecordTime,
    val lanes: List<SleepLane>,
    val bars: List<SleepBar>,
    val totals: Map<SleepLane, Duration>,
    val inBed: Duration
) {
    /** Time spent in the sleeping lanes. Equals [inBed] when the source gave no stages. */
    val asleep: Duration
        get() = if (totals.isEmpty()) inBed else totals.filterKeys { it.asleep }.values.fold(Duration.ZERO, Duration::plus)

    /** Builders for [SleepTimeline]. */
    companion object {
        /**
         * Lays out [session]. Stages are clamped to the session, empty ones are dropped, and stages of unknown type are
         * left out of the lanes. Only lanes that have data are listed.
         */
        fun from(session: SleepSession): SleepTimeline {
            val total = Duration.between(session.start.instant, session.end.instant)
            val totalMillis = total.toMillis().toFloat()
            val clamped = session.stages.mapNotNull { stage ->
                val lane = laneOf(stage.type) ?: return@mapNotNull null
                val from = maxOf(stage.start.instant, session.start.instant)
                val to = minOf(stage.end.instant, session.end.instant)
                if (to.isAfter(from)) Triple(lane, from, to) else null
            }
            val bars = clamped.map { (lane, from, to) ->
                SleepBar(
                    lane,
                    Duration.between(session.start.instant, from).toMillis() / totalMillis,
                    Duration.between(session.start.instant, to).toMillis() / totalMillis
                )
            }
            val totals = clamped.groupBy({ it.first }, { Duration.between(it.second, it.third) })
                .mapValues { (_, list) -> list.fold(Duration.ZERO, Duration::plus) }
            return SleepTimeline(session.start, session.end, SleepLane.entries.filter { it in totals }, bars, totals, total)
        }

        private fun laneOf(type: SleepStageType): SleepLane? = when (type) {
            SleepStageType.AWAKE, SleepStageType.AWAKE_IN_BED, SleepStageType.OUT_OF_BED -> SleepLane.AWAKE
            SleepStageType.REM -> SleepLane.REM
            SleepStageType.LIGHT -> SleepLane.LIGHT
            SleepStageType.DEEP -> SleepLane.DEEP
            SleepStageType.SLEEPING -> SleepLane.ASLEEP
            SleepStageType.UNKNOWN -> null
        }
    }
}

/** Text for sleep: durations like "7 h 42 min", clock times like "11:10 PM", and the TalkBack summary. */
object SleepText {
    private const val MINUTES_PER_HOUR = 60
    private const val SECONDS_PER_MINUTE = 60
    private const val HALF_MINUTE_SECONDS = 30

    /** "7 h 42 min", "2 h", or "45 min". Rounds to the nearest minute. */
    fun duration(value: Duration): String {
        val minutes = (value.seconds + HALF_MINUTE_SECONDS) / SECONDS_PER_MINUTE
        val hours = minutes / MINUTES_PER_HOUR
        val rest = minutes % MINUTES_PER_HOUR
        return when {
            hours == 0L -> "$rest min"
            rest == 0L -> "$hours h"
            else -> "$hours h $rest min"
        }
    }

    /** Clock time in the offset the record was made in, for example "11:10 PM". */
    fun clock(time: RecordTime, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern("h:mm a", locale).format(time.instant.atOffset(time.zoneOffset))

    /**
     * For example "Sleep, 11:10 PM to 6:52 AM, 7 h 42 min asleep. Stages: REM 1 h 50 min, light 4 h 10 min,
     * deep 1 h 20 min, awake 25 min." Describes only.
     */
    fun summary(timeline: SleepTimeline, locale: Locale = Locale.getDefault()): String {
        val span = "${clock(timeline.start, locale)} to ${clock(timeline.end, locale)}"
        if (timeline.totals.isEmpty()) return "Sleep, $span, ${duration(timeline.inBed)} in bed, no stage detail."
        val stages = timeline.lanes.filter { it != SleepLane.ASLEEP }
            .joinToString(", ") { "${it.spoken} ${duration(timeline.totals.getValue(it))}" }
        val tail = if (stages.isEmpty()) "" else " Stages: $stages."
        return "Sleep, $span, ${duration(timeline.asleep)} asleep.$tail"
    }
}
