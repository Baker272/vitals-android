package dev.baker272.vitals.core.charts

import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimelineTest {
    private val offset = ZoneOffset.ofHours(-5)
    private val bedtime = Instant.parse("2026-01-06T04:00:00Z")

    private fun at(minutes: Long) = RecordTime(bedtime.plus(Duration.ofMinutes(minutes)), offset)

    private fun stage(type: SleepStageType, from: Long, to: Long) = SleepStage(type, at(from), at(to))

    private fun session(vararg stages: SleepStage, length: Long = 480) =
        SleepSession("s", at(0), at(length), stages.toList(), DataOrigin("synthetic.app"))

    @Test
    fun `lanes appear in drawing order and only when present`() {
        val timeline = SleepTimeline.from(
            session(
                stage(SleepStageType.LIGHT, 0, 240),
                stage(SleepStageType.DEEP, 240, 360),
                stage(SleepStageType.AWAKE, 360, 380),
                stage(SleepStageType.LIGHT, 380, 480)
            )
        )
        assertEquals(listOf(SleepLane.AWAKE, SleepLane.LIGHT, SleepLane.DEEP), timeline.lanes)
        assertEquals(Duration.ofMinutes(340), timeline.totals.getValue(SleepLane.LIGHT))
        assertEquals(Duration.ofMinutes(460), timeline.asleep)
    }

    @Test
    fun `bars are positioned as fractions of the session`() {
        val bar = SleepTimeline.from(session(stage(SleepStageType.DEEP, 120, 240))).bars.single()
        assertEquals(0.25f, bar.startFraction, 0.001f)
        assertEquals(0.5f, bar.endFraction, 0.001f)
    }

    @Test
    fun `stages outside the session are clamped and unknown stages are dropped`() {
        val timeline = SleepTimeline.from(
            session(
                stage(SleepStageType.REM, -30, 60),
                stage(SleepStageType.UNKNOWN, 60, 120),
                stage(SleepStageType.LIGHT, 500, 560)
            )
        )
        assertEquals(listOf(SleepLane.REM), timeline.lanes)
        assertEquals(0f, timeline.bars.single().startFraction, 0.001f)
    }

    @Test
    fun `a session with no stages falls back to time in bed`() {
        val timeline = SleepTimeline.from(session())
        assertTrue(timeline.lanes.isEmpty())
        assertEquals(Duration.ofMinutes(480), timeline.asleep)
        assertEquals(
            "Sleep, 11:00 PM to 7:00 AM, 8 h in bed, no stage detail.",
            SleepText.summary(timeline, Locale.US)
        )
    }

    @Test
    fun `summary reads in the offset the record was made in`() {
        val timeline = SleepTimeline.from(
            session(
                stage(SleepStageType.LIGHT, 0, 300),
                stage(SleepStageType.DEEP, 300, 400),
                stage(SleepStageType.REM, 400, 460),
                stage(SleepStageType.AWAKE, 460, 480)
            )
        )
        assertEquals(
            "Sleep, 11:00 PM to 7:00 AM, 7 h 40 min asleep. Stages: awake 20 min, REM 1 h, light 5 h, deep 1 h 40 min.",
            SleepText.summary(timeline, Locale.US)
        )
    }

    @Test
    fun `durations are human readable`() {
        assertEquals("45 min", SleepText.duration(Duration.ofMinutes(45)))
        assertEquals("2 h", SleepText.duration(Duration.ofHours(2)))
        assertEquals("7 h 42 min", SleepText.duration(Duration.ofMinutes(462)))
        assertEquals("1 min", SleepText.duration(Duration.ofSeconds(40)))
    }
}
