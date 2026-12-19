package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.sin

/** Synthetic chart inputs for screenshot tests. Numbers come from a sine wave and look synthetic on purpose. */
internal object ChartFixtures {
    private val firstDay = LocalDate.of(2026, 1, 5)

    /** A smooth wave around [center]. [missing] decides which day indexes are gaps. */
    fun wave(days: Int, center: Double, swing: Double, range: UsualRange?, missing: (Int) -> Boolean = { false }): ChartData = ChartData(
        List(days) { i ->
            ChartPoint(firstDay.plusDays(i.toLong()), if (missing(i)) null else center + swing * sin(i * 0.9))
        },
        range
    )

    val steps = wave(14, 8000.0, 2500.0, UsualRange(5500.0, 10500.0))
    val readings = wave(14, 70.0, 6.0, UsualRange(66.0, 74.0))
    val sparse = wave(14, 70.0, 6.0, UsualRange(66.0, 74.0)) { it !in setOf(1, 6, 7, 12) }
    val gapHeavy = wave(14, 8000.0, 2500.0, UsualRange(5500.0, 10500.0)) { it % 3 != 0 }

    private val offset = ZoneOffset.ofHours(-5)
    private val bedtime = Instant.parse("2026-01-06T04:00:00Z")

    private fun at(minutes: Long) = RecordTime(bedtime.plus(Duration.ofMinutes(minutes)), offset)

    val sleep: SleepTimeline = SleepTimeline.from(
        SleepSession(
            "synthetic",
            at(0),
            at(465),
            listOf(
                SleepStage(SleepStageType.LIGHT, at(0), at(80)),
                SleepStage(SleepStageType.DEEP, at(80), at(140)),
                SleepStage(SleepStageType.LIGHT, at(140), at(200)),
                SleepStage(SleepStageType.REM, at(200), at(250)),
                SleepStage(SleepStageType.AWAKE, at(250), at(262)),
                SleepStage(SleepStageType.LIGHT, at(262), at(340)),
                SleepStage(SleepStageType.DEEP, at(340), at(380)),
                SleepStage(SleepStageType.REM, at(380), at(465))
            ),
            DataOrigin("synthetic.app")
        )
    )

    val zones: ZoneBreakdown = ZoneBreakdown.byMaxHeartRate(
        190,
        listOf(100.0, 125.0, 145.0, 160.0, 175.0).zip(listOf(6L, 14L, 18L, 9L, 3L)) { bpm, minutes ->
            HeartRateSpan(bpm, Duration.ofMinutes(minutes))
        }
    )
}
