package dev.baker272.vitals.data.repository

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.core.model.TypicalRangePolicy
import dev.baker272.vitals.domain.insights.BaselineCalculator
import dev.baker272.vitals.domain.insights.BaselineResult
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Test

/** Synthetic sleep only: round times on dates in 2030, written by placeholder packages. */
class SleepNightsTest {
    private val offset = ZoneOffset.ofHours(-5)
    private val watch = DataOrigin("com.example.watch")
    private val otherApp = DataOrigin("com.example.other")
    private val start = LocalDate.of(2030, 3, 1)
    private var ids = 0

    private fun at(date: LocalDate, hour: Int, minute: Int = 0) =
        RecordTime(LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)).toInstant(offset), offset)

    private fun session(from: RecordTime, to: RecordTime, origin: DataOrigin = watch, stages: List<SleepStage> = emptyList()) =
        SleepSession("s${ids++}", from, to, stages, origin)

    private fun hours(sleep: Double) = sleep / 3600.0

    private fun value(series: dev.baker272.vitals.core.model.DailySeries, date: LocalDate) =
        (series.days.single { it.date == date } as? DailyValue.Present)?.value

    @Test
    fun `a nap on its own is not a night`() {
        val day = start
        val series = DailySeriesBuilder.buildSleep(day..day, listOf(session(at(day, 14), at(day, 14, 40))))
        assertThat(series.days.single()).isInstanceOf(DailyValue.Missing::class.java)
    }

    @Test
    fun `a nap does not add to the night`() {
        val day = start.plusDays(1)
        val sessions = listOf(session(at(start, 23), at(day, 7)), session(at(day, 14), at(day, 15, 30)))
        assertThat(hours(value(DailySeriesBuilder.buildSleep(day..day, sessions), day)!!)).isEqualTo(8.0)
    }

    @Test
    fun `a split night is joined`() {
        val day = start.plusDays(1)
        val sessions = listOf(session(at(start, 23), at(day, 2)), session(at(day, 2, 45), at(day, 7)))
        val series = DailySeriesBuilder.buildSleep(day..day, sessions)
        assertThat(hours(value(series, day)!!)).isEqualTo(7.25)
        assertThat((series.days.single() as DailyValue.Present).sampleCount).isEqualTo(2)
    }

    @Test
    fun `the same night from two apps counts once`() {
        val day = start.plusDays(1)
        val sessions = listOf(session(at(start, 23), at(day, 7)), session(at(start, 23, 15), at(day, 7, 15), origin = otherApp))
        assertThat(hours(value(DailySeriesBuilder.buildSleep(day..day, sessions), day)!!)).isEqualTo(8.25)
    }

    @Test
    fun `awake stages are not asleep, even across overlapping sessions`() {
        val day = start.plusDays(1)
        val staged =
            session(
                at(start, 23),
                at(day, 7),
                stages =
                    listOf(
                        SleepStage(SleepStageType.LIGHT, at(start, 23), at(day, 3)),
                        SleepStage(SleepStageType.AWAKE, at(day, 3), at(day, 4)),
                        SleepStage(SleepStageType.DEEP, at(day, 4), at(day, 7))
                    )
            )
        assertThat(hours(value(DailySeriesBuilder.buildSleep(day..day, listOf(staged)), day)!!)).isEqualTo(7.0)
    }

    @Test
    fun `a long daytime sleep after a night shift still counts`() {
        val day = start
        val series = DailySeriesBuilder.buildSleep(day..day, listOf(session(at(day, 8), at(day, 14))))
        assertThat(hours(value(series, day)!!)).isEqualTo(6.0)
    }

    @Test
    fun `a short night inside the core night still counts`() {
        val day = start
        val series = DailySeriesBuilder.buildSleep(day..day, listOf(session(at(day, 2), at(day, 4, 30))))
        assertThat(hours(value(series, day)!!)).isEqualTo(2.5)
    }

    /**
     * Reproduces the wide usual range seen on a phone: 7 to 8 hour nights, 20 to 90 minute naps, nap-only days,
     * split nights and nights written by a second app.
     */
    private fun messyMonth(): List<SleepSession> {
        val sessions = mutableListOf<SleepSession>()
        for (i in 0 until 35) {
            val evening = start.plusDays(i.toLong())
            val morning = evening.plusDays(1)
            val wake = at(morning, 6).instant.plus(Duration.ofMinutes(15L * (i % 5)))
            val wakeTime = RecordTime(wake, offset)
            when {
                i % 9 == 4 -> Unit

                // No night recorded, only a nap below.
                i % 7 == 3 -> {
                    sessions += session(at(evening, 23), at(morning, 2))
                    sessions += session(at(morning, 2, 40), wakeTime)
                }

                i % 6 == 5 -> {
                    sessions += session(at(evening, 23), wakeTime)
                    sessions += session(at(evening, 23, 10), wakeTime, origin = otherApp)
                }

                else -> sessions += session(at(evening, 23), wakeTime)
            }
            if (i % 3 == 0 || i % 9 == 4) {
                val napStart = at(morning, 14)
                sessions += session(napStart, RecordTime(napStart.instant.plus(Duration.ofMinutes(20L + 10 * (i % 8))), offset))
            }
        }
        return sessions
    }

    @Test
    fun `usual sleep range stays narrow with naps, split nights and duplicates`() {
        val sessions = messyMonth()
        val days = start.plusDays(1)..start.plusDays(35)
        val policy = MetricCatalog[MetricId.SLEEP_DURATION].typicalRange as TypicalRangePolicy.PersonalBaseline

        // The old roll-up summed every session ending on a day. Its range spanned naps and doubled nights.
        val naive =
            DailySeriesBuilder.build(MetricId.SLEEP_DURATION, days, emptyList()).copy(
                days =
                    days.start.datesUntil(days.endInclusive.plusDays(1)).toList().map { date ->
                        val ending = sessions.filter { it.end.localDate == date }
                        if (ending.isEmpty()) {
                            DailyValue.Missing(date)
                        } else {
                            DailyValue.Present(
                                date,
                                ending.sumOf {
                                    it.asleepDuration.seconds
                                }.toDouble(),
                                sampleCount = ending.size
                            )
                        }
                    }
            )
        val before = (BaselineCalculator.baselineFor(naive, policy, days.endInclusive.plusDays(1)) as BaselineResult.Available).baseline
        assertThat(hours(before.high - before.low)).isGreaterThan(4.0)

        val after =
            (
                BaselineCalculator.baselineFor(
                    DailySeriesBuilder.buildSleep(days, sessions),
                    policy,
                    days.endInclusive.plusDays(1)
                ) as BaselineResult.Available
                )
                .baseline
        assertThat(hours(after.low)).isAtLeast(6.5)
        assertThat(hours(after.high)).isAtMost(8.5)
        assertThat(hours(after.high - after.low)).isLessThan(1.5)
    }
}
