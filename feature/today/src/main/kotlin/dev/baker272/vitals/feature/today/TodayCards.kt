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
import dev.baker272.vitals.core.model.MetricUnit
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
    fun total(
        id: TodayCardId,
        metric: MetricId,
        series: DailySeries,
        availability: MetricAvailability?,
        source: String? = null
    ): TodayCard = gated(id, availability, OpenTarget.Metric(metric)) {
        val descriptor = MetricCatalog[metric]
        val present = series.days.lastOrNull()?.takeIf { it.date == today } as? DailyValue.Present
        val content = present?.let { CardContent.Value(text.format(descriptor.unit, it.value), CardDetail.SoFarToday) }
        TodayCard(
            id,
            content ?: CardContent.NoData,
            drift(series, metric),
            trend = trendWithUsual(series, metric, today, includeToday = false),
            source = source,
            target = OpenTarget.Metric(metric)
        )
    }

    /** The latest reading of a spot metric such as blood oxygen or weight, with where it came from. */
    fun spot(metric: MetricId, series: DailySeries, origin: DataOrigin?, availability: MetricAvailability?, showDrift: Boolean): TodayCard {
        val id =
            when (metric) {
                MetricId.WEIGHT -> TodayCardId.WEIGHT
                MetricId.ENERGY_SCORE -> TodayCardId.ENERGY_SCORE
                MetricId.SLEEP_SCORE -> TodayCardId.SLEEP_SCORE
                else -> TodayCardId.BLOOD_OXYGEN
            }
        return gated(id, availability, OpenTarget.Metric(metric)) { spotCard(id, metric, series, origin, showDrift) }
    }

    /**
     * Skin temperature as the difference between the latest day and the owner's usual, never an absolute. Until a usual
     * exists the card says so and shows nothing else.
     */
    fun skinTemperature(series: DailySeries, origin: DataOrigin?, availability: MetricAvailability?): TodayCard {
        val id = TodayCardId.SKIN_TEMPERATURE
        val metric = MetricId.SKIN_TEMPERATURE
        return gated(id, availability, OpenTarget.Metric(metric)) {
            val usual = DriftSummaries.of(series, MetricCatalog[metric], today)?.baseline?.median
            val latest = series.days.lastOrNull { it is DailyValue.Present } as? DailyValue.Present
            if (usual == null || latest == null) {
                TodayCard(id, CardContent.NoData, target = OpenTarget.Metric(metric))
            } else {
                val delta = series.shiftedBy(usual)
                val shown = text.format(MetricUnit.DEGREES_CELSIUS_DELTA, latest.value - usual)
                TodayCard(
                    id,
                    CardContent.Value(shown, CardDetail.DifferenceFromUsual(TimeText.day(latest.date, locale))),
                    trend = trendOf(delta, today, includeToday = true, band = null),
                    source = origin?.let(OriginText::describe),
                    target = OpenTarget.Metric(metric)
                )
            }
        }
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
            // Samsung's scores are shown as Samsung computed them and are not compared with anything, so no usual range band.
            trend = if (metric in SAMSUNG_SCORES) {
                trendOf(series, today, includeToday = true, band = null)
            } else {
                trendWithUsual(series, metric, today, includeToday = true)
            },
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
                trend = trendWithUsual(series, MetricId.SLEEP_DURATION, today, includeToday = true),
                source = session?.origin?.let(OriginText::describe),
                target = OpenTarget.Sleep
            )
        }

    /**
     * Workout minutes, the total duration of today's workouts. A day with no workouts is a real zero, but without permission to
     * read workouts there is nothing to count, so that is missing data. There is no usual range for it.
     */
    fun activeMinutes(workouts: List<WorkoutSession>, allowed: Boolean = true): TodayCard {
        val total = workouts.fold(Duration.ZERO) { sum, workout -> sum + workout.duration }
        val label = TimeText.duration(total)
        val content =
            when {
                !allowed -> CardContent.NoData
                workouts.isEmpty() -> CardContent.Value(DisplayValue(label, "", label), CardDetail.NoWorkoutsToday)
                else -> CardContent.Value(DisplayValue(label, "", label), CardDetail.AcrossWorkouts(workouts.size))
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
}
