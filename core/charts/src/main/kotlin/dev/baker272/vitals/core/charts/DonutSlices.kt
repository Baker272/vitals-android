package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.designsystem.theme.SleepStageHue
import dev.baker272.vitals.core.model.HeartRateBand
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
            timeline.totals[lane]?.let { DonutSlice(lane.label, it.toMillis().toDouble(), SleepText.duration(it), sleepColor(lane)) }
        }.ifEmpty {
            listOf(
                DonutSlice(
                    SleepLane.ASLEEP.label,
                    timeline.inBed.toMillis().toDouble(),
                    SleepText.duration(timeline.inBed),
                    SliceColor.Stage(SleepStageHue.DEEP)
                )
            )
        }
        return DonutContent("Sleep", slices, SleepText.duration(timeline.asleep), "asleep")
    }

    /** Time per heart rate zone of one workout. */
    fun zones(breakdown: ZoneBreakdown): DonutContent {
        val slices = breakdown.slices.mapIndexed { i, slice ->
            DonutSlice(slice.label, slice.duration.toMillis().toDouble(), durationOrNone(slice.duration), SliceColor.Category(i))
        }
        return DonutContent("Heart rate zones", slices, SleepText.duration(breakdown.total), "with readings")
    }

    /**
     * Heart rate today by band. With a max heart rate set the bands are "Zone 1" to "Zone 5" in the categorical colors and the
     * time below Zone 1 is quiet grey. Without one they are plain bpm ranges in one hue, lowest to highest, never an age formula.
     */
    fun heartRateBands(bands: List<HeartRateBand>): DonutContent {
        val zoned = bands.any { it.zone != null }
        val slices = bands.mapIndexed { i, band ->
            val zone = band.zone
            val color = when {
                !zoned -> SliceColor.Ramp(i, bands.size)
                zone == null -> SliceColor.Neutral
                else -> SliceColor.Category(zone - 1)
            }
            DonutSlice(bandLabel(band), band.time.toMillis().toDouble(), durationOrNone(band.time), color)
        }
        val total = bands.fold(Duration.ZERO) { acc, band -> acc + band.time }
        return DonutContent("Heart rate today", slices, SleepText.duration(total), "with readings")
    }

    private fun bandLabel(band: HeartRateBand): String = when {
        band.zone != null -> "Zone ${band.zone}"
        band.lowBpm == null -> if (band.highBpm == null) "All readings" else "Below ${band.highBpm} bpm"
        band.highBpm == null -> "${band.lowBpm} bpm and up"
        else -> "${band.lowBpm} to ${band.highBpm} bpm"
    }

    /** A day total split into morning, afternoon and evening. [format] renders each part, for example "2,800". */
    fun partsOfDay(title: String, unitLabel: String, parts: PartsOfDay, format: (Double) -> String): DonutContent {
        val slices = listOf(
            DonutSlice("Morning", parts.morning, format(parts.morning), SliceColor.Category(0)),
            DonutSlice("Afternoon", parts.afternoon, format(parts.afternoon), SliceColor.Category(1)),
            DonutSlice("Evening", parts.evening, format(parts.evening), SliceColor.Category(2))
        )
        return DonutContent(title, slices, format(parts.morning + parts.afternoon + parts.evening), unitLabel)
    }

    private fun durationOrNone(time: Duration) = if (time.isZero) "none" else SleepText.duration(time)

    private fun sleepColor(lane: SleepLane) = when (lane) {
        SleepLane.AWAKE -> SliceColor.Stage(SleepStageHue.AWAKE)
        SleepLane.LIGHT -> SliceColor.Stage(SleepStageHue.LIGHT)
        SleepLane.DEEP, SleepLane.ASLEEP -> SliceColor.Stage(SleepStageHue.DEEP)
        SleepLane.REM -> SliceColor.Stage(SleepStageHue.REM)
    }
}
