package dev.baker272.vitals.feature.sleep

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.SleepLane
import dev.baker272.vitals.core.charts.SleepTimeline
import dev.baker272.vitals.core.charts.UsualRange
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.domain.insights.DriftSummaries
import java.time.LocalDate
import java.util.Locale

/** Builds [SleepContent] from cached sessions. Pure, so every rule is unit tested. */
internal class SleepContentBuilder(private val today: LocalDate, private val text: ValueText, private val locale: Locale) {
    private val descriptor = MetricCatalog[MetricId.SLEEP_DURATION]

    /**
     * @param sessions sleep sessions in the readable window, oldest first.
     * @param series time asleep per night in seconds, at least thirty days ending today.
     * @param selectedId the night to show, or null for the latest.
     */
    fun build(
        sessions: List<SleepSession>,
        series: DailySeries,
        selectedId: String?,
        range: SleepRange,
        updatedText: String
    ): SleepUiState {
        if (sessions.isEmpty()) return SleepUiState.NoData
        val chosen = sessions.firstOrNull { it.sourceId == selectedId } ?: sessions.last()
        val summary = DriftSummaries.of(series, descriptor, today)
        val usualRange = summary?.baseline?.let { UsualRange(it.low, it.high) }
        return SleepUiState.Ready(
            SleepContent(
                night = night(chosen, isLast = chosen == sessions.last()),
                nights = sessions.takeLast(MAX_NIGHTS).reversed().map(::choice),
                range = range,
                trend = ChartData.from(DailySeries(series.metric, series.days.takeLast(range.days)), usualRange),
                status = summary?.status,
                usual = summary?.baseline?.let { UsualSleep(text.range(descriptor.unit, it.low, it.high), summary.windowDays) },
                updatedText = updatedText
            )
        )
    }

    private fun choice(session: SleepSession) = NightChoice(
        id = session.sourceId,
        wokeText = TimeText.day(session.end.localDate, locale),
        asleepText = TimeText.duration(session.asleepDuration)
    )

    private fun night(session: SleepSession, isLast: Boolean): NightDetail {
        val timeline = SleepTimeline.from(session)
        return NightDetail(
            id = session.sourceId,
            wokeText = TimeText.day(session.end.localDate, locale),
            isLastNight = isLast && session.end.localDate == today,
            asleepText = TimeText.duration(session.asleepDuration),
            inBedText = TimeText.duration(session.duration),
            timeline = timeline,
            stages = timeline.lanes.filter {
                it != SleepLane.ASLEEP
            }.map { StageTotal(it, TimeText.duration(timeline.totals.getValue(it))) },
            source = OriginText.describe(session.origin)
        )
    }

    private companion object {
        const val MAX_NIGHTS = 14
    }
}
