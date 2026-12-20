package dev.baker272.vitals.feature.today

import dev.baker272.vitals.core.charts.ChartData
import dev.baker272.vitals.core.charts.UsualRange
import dev.baker272.vitals.core.common.DisplayValue
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.domain.insights.DriftStatus
import dev.baker272.vitals.domain.insights.DriftSummaries
import java.time.Duration
import java.time.LocalDate
import java.util.Locale

/** Builds Today cards from cached data. Pure, so every rule is unit tested. */
internal class TodayCards(private val today: LocalDate, private val text: ValueText, private val locale: Locale) {
    /** A day's running total, such as steps. The day is still growing, so drift is judged up to yesterday. */
    fun total(id: TodayCardId, metric: MetricId, series: DailySeries, availability: MetricAvailability?): TodayCard =
        gated(id, availability, OpenTarget.Metric(metric)) {
            val descriptor = MetricCatalog[metric]
            val present = series.days.lastOrNull()?.takeIf { it.date == today } as? DailyValue.Present
            val content = present?.let { CardContent.Value(text.format(descriptor.unit, it.value), CardDetail.SoFarToday) }
            TodayCard(
                id,
                content ?: CardContent.NoData,
                drift(series, metric),
                trend = trend(series, metric, includeToday = false),
                target = OpenTarget.Metric(metric)
            )
        }

    /** The latest reading of a spot metric such as blood oxygen or weight, with where it came from. */
    fun spot(metric: MetricId, series: DailySeries, origin: DataOrigin?, availability: MetricAvailability?, showDrift: Boolean): TodayCard {
        val id = if (metric == MetricId.WEIGHT) TodayCardId.WEIGHT else TodayCardId.BLOOD_OXYGEN
        return gated(id, availability, OpenTarget.Metric(metric)) { spotCard(id, metric, series, origin, showDrift) }
    }

    private fun spotCard(id: TodayCardId, metric: MetricId, series: DailySeries, origin: DataOrigin?, showDrift: Boolean): TodayCard {
        val latest = series.days.lastOrNull { it is DailyValue.Present } as? DailyValue.Present
        val content =
            latest?.let {
                CardContent.Value(text.format(MetricCatalog[metric].unit, it.value), CardDetail.RecordedOn(TimeText.day(it.date, locale)))
            }
        return TodayCard(
            id = id,
            content = content ?: CardContent.NoData,
            drift = if (showDrift) drift(series, metric) else null,
            trend = trend(series, metric, includeToday = true),
            source = origin?.let(OriginText::describe),
            target = OpenTarget.Metric(metric)
        )
    }

    /** Latest heart rate reading and today's range. Heart rate has no usual range, so it never shows a badge. */
    fun heartRate(readings: List<Measurement>, daySeries: DailySeries, availability: MetricAvailability?): TodayCard =
        gated(TodayCardId.HEART_RATE, availability, OpenTarget.Metric(MetricId.HEART_RATE)) {
            val latest = readings.lastOrNull()
            val day = daySeries.days.lastOrNull() as? DailyValue.Present
            val unit = MetricCatalog[MetricId.HEART_RATE].unit
            val content =
                latest?.let {
                    val low = day?.min ?: it.value
                    val high = day?.max ?: it.value
                    val range = CardDetail.HeartRateRange(
                        latestAt = TimeText.timeOfDay(it.end.instant, it.end.zoneOffset, locale),
                        low = text.format(unit, low).number,
                        high = text.format(unit, high).number
                    )
                    CardContent.Value(text.format(unit, it.value), range)
                }
            TodayCard(
                id = TodayCardId.HEART_RATE,
                content = content ?: CardContent.NoData,
                source = latest?.origin?.let(OriginText::describe),
                target = OpenTarget.Metric(MetricId.HEART_RATE)
            )
        }

    /** Last night's sleep: time asleep in the latest session that ended in the last two days. */
    fun sleep(session: SleepSession?, series: DailySeries, availability: MetricAvailability?): TodayCard =
        gated(TodayCardId.SLEEP, availability, OpenTarget.Sleep) {
            val content =
                session?.let {
                    val woke = it.end.localDate
                    val detail =
                        if (woke == today) {
                            CardDetail.WokeAt(TimeText.timeOfDay(it.end.instant, it.end.zoneOffset, locale))
                        } else {
                            CardDetail.RecordedOn(TimeText.day(woke, locale))
                        }
                    val asleep = it.asleepDuration.seconds.toDouble()
                    CardContent.Value(text.format(MetricCatalog[MetricId.SLEEP_DURATION].unit, asleep), detail)
                }
            TodayCard(
                id = TodayCardId.SLEEP,
                content = content ?: CardContent.NoData,
                drift = drift(series, MetricId.SLEEP_DURATION),
                trend = trend(series, MetricId.SLEEP_DURATION, includeToday = true),
                source = session?.origin?.let(OriginText::describe),
                target = OpenTarget.Sleep
            )
        }

    /** Active minutes, the total duration of today's workouts. There is no usual range for it. */
    fun activeMinutes(workouts: List<WorkoutSession>): TodayCard {
        val total = workouts.fold(Duration.ZERO) { sum, workout -> sum + workout.duration }
        val content =
            if (workouts.isEmpty()) {
                CardContent.NoData
            } else {
                val label = TimeText.duration(total)
                CardContent.Value(DisplayValue(label, "", label), CardDetail.AcrossWorkouts(workouts.size))
            }
        return TodayCard(
            TodayCardId.ACTIVE_MINUTES,
            content,
            source = OriginText.describeAll(
                workouts.map {
                    it.origin
                }
            ),
            target = OpenTarget.Workouts
        )
    }

    /** Today's workouts, newest first. */
    fun workouts(workouts: List<WorkoutSession>): TodayCard {
        val content =
            if (workouts.isEmpty()) {
                CardContent.NoData
            } else {
                CardContent.Workouts(
                    workouts.map {
                        WorkoutLine(
                            category = it.category,
                            title = it.title,
                            duration = TimeText.duration(it.duration),
                            startedAt = TimeText.timeOfDay(it.start.instant, it.start.zoneOffset, locale)
                        )
                    }
                )
            }
        return TodayCard(
            TodayCardId.WORKOUTS,
            content,
            source = OriginText.describeAll(
                workouts.map {
                    it.origin
                }
            ),
            target = OpenTarget.Workouts
        )
    }

    private fun gated(id: TodayCardId, availability: MetricAvailability?, target: OpenTarget, build: () -> TodayCard): TodayCard =
        when (availability) {
            MetricAvailability.PERMISSION_MISSING -> TodayCard(id, CardContent.PermissionMissing)
            MetricAvailability.UNSUPPORTED -> TodayCard(id, CardContent.Unavailable)
            else -> build().copy(target = target)
        }

    /**
     * The last [TREND_DAYS] days for a card's sparkline, or null when fewer than two days have a value and there is no shape
     * to show. Running totals leave today out because it is still growing and would always look like a dip.
     */
    private fun trend(series: DailySeries, metric: MetricId, includeToday: Boolean): ChartData? {
        val days = series.days.filter { if (includeToday) it.date <= today else it.date < today }.takeLast(TREND_DAYS)
        if (days.count { it is DailyValue.Present } < MIN_TREND_VALUES) return null
        val baseline = DriftSummaries.of(series, MetricCatalog[metric], today)?.baseline
        return ChartData.from(DailySeries(metric, days), baseline?.let { UsualRange(it.low, it.high) })
    }

    private fun drift(series: DailySeries, metric: MetricId): DriftInfo? {
        val summary = DriftSummaries.of(series, MetricCatalog[metric], today) ?: return null
        val unit = MetricCatalog[metric].unit
        val usual = summary.baseline?.let { text.range(unit, it.low, it.high) }
        val kind =
            when (summary.status) {
                DriftStatus.STEADY -> DriftKind.STEADY
                DriftStatus.ABOVE -> DriftKind.ABOVE
                DriftStatus.BELOW -> DriftKind.BELOW
                DriftStatus.LEARNING -> DriftKind.LEARNING
            }
        return DriftInfo(kind, usual, summary.windowDays)
    }

    private companion object {
        const val TREND_DAYS = 7
        const val MIN_TREND_VALUES = 2
    }
}
