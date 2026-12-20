package dev.baker272.vitals.feature.metric

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.baker272.vitals.core.designsystem.component.InfoContent
import dev.baker272.vitals.core.designsystem.component.MetricStatus
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.domain.insights.DriftStatus

internal fun MetricRange.labelRes() = when (this) {
    MetricRange.DAY -> R.string.range_day
    MetricRange.WEEK -> R.string.range_week
    MetricRange.MONTH -> R.string.range_month
}

internal fun StatKind.labelRes() = when (this) {
    StatKind.TOTAL -> R.string.stat_total
    StatKind.AVERAGE -> R.string.stat_average
    StatKind.LOWEST -> R.string.stat_lowest
    StatKind.HIGHEST -> R.string.stat_highest
    StatKind.DAYS_WITH_DATA -> R.string.stat_days_with_data
}

internal fun DriftStatus.toPill() = when (this) {
    DriftStatus.STEADY -> MetricStatus.InRange
    DriftStatus.ABOVE -> MetricStatus.AboveUsual
    DriftStatus.BELOW -> MetricStatus.BelowUsual
    DriftStatus.LEARNING -> MetricStatus.NoBaseline
}

@Composable
internal fun headlineCaption(headline: Headline): String = when {
    headline.kind == HeadlineKind.AVERAGE -> stringResource(R.string.headline_average, headline.days)
    headline.isToday -> stringResource(R.string.headline_today)
    else -> stringResource(R.string.headline_latest_day, headline.dayText.orEmpty())
}

/** One plain sentence that restates the chart in words. */
@Composable
internal fun summaryLine(content: MetricContent): String {
    val headline = content.headline.value.text
    val base =
        when {
            content.metric == MetricId.SKIN_TEMPERATURE && content.range == MetricRange.DAY ->
                stringResource(R.string.summary_difference_day, headline)

            content.metric == MetricId.SKIN_TEMPERATURE ->
                stringResource(R.string.summary_difference, headline, content.range.days)

            content.range == MetricRange.DAY -> stringResource(R.string.summary_day, headline)

            MetricCatalog[content.metric].aggregation == AggregationKind.SUM ->
                stringResource(R.string.summary_total, headline, content.range.days)

            else -> stringResource(R.string.summary_spot, headline, content.range.days)
        }
    val usual = content.usual?.let { stringResource(R.string.usual_line, it.text) }
    return listOfNotNull(base, usual).joinToString(" ")
}

@Composable
private fun whatText(content: MetricContent): String = when (content.metric) {
    MetricId.STEPS -> stringResource(R.string.info_what_steps)
    MetricId.DISTANCE -> stringResource(R.string.info_what_distance)
    MetricId.HEART_RATE -> stringResource(R.string.info_what_heart_rate)
    MetricId.OXYGEN_SATURATION -> stringResource(R.string.info_what_blood_oxygen)
    MetricId.WEIGHT -> stringResource(R.string.info_what_weight)
    MetricId.ENERGY_SCORE -> stringResource(R.string.info_what_energy_score)
    MetricId.SLEEP_SCORE -> stringResource(R.string.info_what_sleep_score)
    MetricId.SKIN_TEMPERATURE -> stringResource(R.string.info_what_skin_temperature)
    MetricId.ACTIVE_TIME -> stringResource(R.string.info_what_active_time)
    MetricId.FLOORS_CLIMBED -> stringResource(R.string.info_what_floors)
    else -> stringResource(R.string.info_what_generic, content.title.lowercase())
}

/** The "?" bubble text: what the number is, where it came from and how it was calculated. */
@Composable
internal fun infoContent(content: MetricContent): InfoContent {
    val what = whatText(content)
    val source =
        content.source
            ?: if (content.metric in TIER2_ONLY) {
                stringResource(R.string.info_source_none_samsung)
            } else if (MetricCatalog[content.metric].aggregation == AggregationKind.SUM) {
                stringResource(R.string.info_source_combined)
            } else {
                stringResource(R.string.info_source_none)
            }
    val how =
        when {
            content.metric == MetricId.SKIN_TEMPERATURE -> stringResource(R.string.info_how_difference)

            content.metric in NO_USUAL_RANGE -> stringResource(R.string.info_how_no_range)

            content.status == DriftStatus.LEARNING -> stringResource(R.string.info_how_learning)

            MetricCatalog[content.metric].aggregation == AggregationKind.SUM ->
                stringResource(R.string.info_how_total, content.usual?.windowDays ?: 0)

            else -> stringResource(R.string.info_how_spot, content.usual?.windowDays ?: 0)
        }
    return InfoContent(content.title, what, source, how)
}
