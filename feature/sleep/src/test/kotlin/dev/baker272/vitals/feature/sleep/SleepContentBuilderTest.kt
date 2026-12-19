package dev.baker272.vitals.feature.sleep

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.data.repository.DailySeriesBuilder
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Test

class SleepContentBuilderTest {
    private val today = LocalDate.of(2030, 1, 31)
    private val offset = ZoneOffset.UTC
    private val builder = SleepContentBuilder(today, ValueText(UnitSystem.US, Locale.US), Locale.US)

    private fun session(id: String, wokeOn: LocalDate, hours: Long = 8, withStages: Boolean = true): SleepSession {
        val end = wokeOn.atTime(7, 0).toInstant(offset)
        val start = end.minus(Duration.ofHours(hours))
        fun at(instant: Instant) = RecordTime(instant, offset)
        val stages =
            if (withStages) {
                listOf(
                    SleepStage(SleepStageType.LIGHT, at(start), at(start.plus(Duration.ofHours(hours - 2)))),
                    SleepStage(
                        SleepStageType.DEEP,
                        at(start.plus(Duration.ofHours(hours - 2))),
                        at(start.plus(Duration.ofHours(hours - 1)))
                    ),
                    SleepStage(SleepStageType.AWAKE, at(start.plus(Duration.ofHours(hours - 1))), at(end))
                )
            } else {
                emptyList()
            }
        return SleepSession(id, at(start), at(end), stages, DataOrigin("com.example.synthetic.app"))
    }

    private fun sessions(count: Int) = List(count) { session("s$it", today.minusDays((count - 1 - it).toLong())) }

    private fun build(list: List<SleepSession>, selected: String? = null, range: SleepRange = SleepRange.WEEK) = builder.build(
        list,
        DailySeriesBuilder.buildSleep(today.minusDays(59)..today, list),
        selected,
        range,
        "5 min ago"
    )

    private fun ready(state: SleepUiState) = (state as SleepUiState.Ready).content

    @Test
    fun `no sessions is a no data state`() {
        assertThat(build(emptyList())).isEqualTo(SleepUiState.NoData)
    }

    @Test
    fun `latest night is shown by default with asleep time and stage totals`() {
        val content = ready(build(sessions(10)))
        assertThat(content.night.id).isEqualTo("s9")
        assertThat(content.night.isLastNight).isTrue()
        assertThat(content.night.asleepText).isEqualTo("7 h")
        assertThat(content.night.inBedText).isEqualTo("8 h")
        assertThat(content.night.stages.map { it.text }).containsExactly("1 h", "6 h", "1 h").inOrder()
    }

    @Test
    fun `a chosen night replaces the latest and is no longer last night`() {
        val content = ready(build(sessions(10), selected = "s7"))
        assertThat(content.night.id).isEqualTo("s7")
        assertThat(content.night.isLastNight).isFalse()
    }

    @Test
    fun `an unknown selection falls back to the latest night`() {
        assertThat(ready(build(sessions(3), selected = "gone")).night.id).isEqualTo("s2")
    }

    @Test
    fun `the picker lists recent nights newest first and the trend follows the range`() {
        val week = ready(build(sessions(40)))
        assertThat(week.nights.first().id).isEqualTo("s39")
        assertThat(week.nights).hasSize(14)
        assertThat(week.trend.points).hasSize(7)
        assertThat(ready(build(sessions(40), range = SleepRange.MONTH)).trend.points).hasSize(30)
    }

    @Test
    fun `steady nights give a usual range and an in range status`() {
        val content = ready(build(sessions(40)))
        assertThat(content.usual?.windowDays).isEqualTo(28)
        assertThat(content.trend.usualRange).isNotNull()
    }

    @Test
    fun `a session without stages has no stage rows and names the writing app`() {
        val content = ready(build(listOf(session("only", today, withStages = false))))
        assertThat(content.night.stages).isEmpty()
        assertThat(content.night.source).isEqualTo("another app")
    }
}
