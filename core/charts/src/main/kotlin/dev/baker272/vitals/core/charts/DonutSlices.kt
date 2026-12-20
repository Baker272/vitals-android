package dev.baker272.vitals.core.charts

import java.time.Duration
import java.util.Locale

/** What a donut shows: its [slices], the big [centerValue] with its [centerLabel], and a spoken [summary]. */
data class DonutContent(val title: String, val slices: List<DonutSlice>, val centerValue: String, val centerLabel: String) {
    /** One TalkBack sentence, for example "Sleep, 7 h 12 min asleep: light 3 h 40 min, deep 1 h 20 min." */
    val summary: String
        get() {
            val present = slices.filter { it.value > 0.0 }
            if (present.isEmpty()) return "$title, no data."
            val parts = present.joinToString(", ") { "${it.label.lowercase(Locale.ROOT)} ${it.valueText}" }
            return "$title, $centerValue $centerLabel: $parts."
        }
}

/** A day total split into three parts, in one unit. */
data class PartsOfDay(val morning: Double, val afternoon: Double, val evening: Double)

/** Builders that turn the domain types into [DonutContent]. */
object DonutSlices {
    /** Sleep stages for one night, in the order awake, light, deep, REM. Without stage detail it is one "Asleep" slice. */
    fun sleep(timeline: SleepTimeline): DonutContent {
        val order = listOf(SleepLane.AWAKE, SleepLane.LIGHT, SleepLane.DEEP, SleepLane.REM, SleepLane.ASLEEP)
        val slices = order.mapNotNull { lane ->
            timeline.totals[lane]?.let { DonutSlice(lane.label, it.toMillis().toDouble(), SleepText.duration(it), sleepTone(lane)) }
        }.ifEmpty {
            listOf(
                DonutSlice(
                    SleepLane.ASLEEP.label,
                    timeline.inBed.toMillis().toDouble(),
                    SleepText.duration(timeline.inBed),
                    DonutTone.STRONG
                )
            )
        }
        return DonutContent("Sleep", slices, SleepText.duration(timeline.asleep), "asleep")
    }

    /** Time per heart rate zone of one workout. */
    fun zones(breakdown: ZoneBreakdown): DonutContent {
        val tones = listOf(DonutTone.QUIET, DonutTone.SOFT, DonutTone.MID, DonutTone.STRONG, DonutTone.DRIFT)
        val slices = breakdown.slices.mapIndexed { i, slice ->
            DonutSlice(slice.label, slice.duration.toMillis().toDouble(), durationOrNone(slice.duration), tones[i % tones.size])
        }
        return DonutContent("Heart rate zones", slices, SleepText.duration(breakdown.total), "with readings")
    }

    /** Heart rate today by range: resting, light, moderate and high. */
    fun heartRateDay(resting: Duration, light: Duration, moderate: Duration, high: Duration): DonutContent {
        val parts = listOf(
            Triple("Resting", resting, DonutTone.QUIET),
            Triple("Light", light, DonutTone.SOFT),
            Triple("Moderate", moderate, DonutTone.STRONG),
            Triple("High", high, DonutTone.DRIFT)
        )
        val total = parts.fold(Duration.ZERO) { acc, part -> acc + part.second }
        val slices = parts.map { (label, time, tone) -> DonutSlice(label, time.toMillis().toDouble(), durationOrNone(time), tone) }
        return DonutContent("Heart rate today by range", slices, SleepText.duration(total), "with readings")
    }

    /** A day total split into morning, afternoon and evening. [format] renders each part, for example "2,800". */
    fun partsOfDay(title: String, unitLabel: String, parts: PartsOfDay, format: (Double) -> String): DonutContent {
        val slices = listOf(
            DonutSlice("Morning", parts.morning, format(parts.morning), DonutTone.SOFT),
            DonutSlice("Afternoon", parts.afternoon, format(parts.afternoon), DonutTone.MID),
            DonutSlice("Evening", parts.evening, format(parts.evening), DonutTone.STRONG)
        )
        return DonutContent(title, slices, format(parts.morning + parts.afternoon + parts.evening), unitLabel)
    }

    private fun durationOrNone(time: Duration) = if (time.isZero) "none" else SleepText.duration(time)

    private fun sleepTone(lane: SleepLane) = when (lane) {
        SleepLane.AWAKE -> DonutTone.QUIET
        SleepLane.LIGHT -> DonutTone.SOFT
        SleepLane.DEEP, SleepLane.ASLEEP -> DonutTone.STRONG
        SleepLane.REM -> DonutTone.DRIFT
    }
}
