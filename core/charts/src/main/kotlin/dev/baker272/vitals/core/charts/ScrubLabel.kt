package dev.baker272.vitals.core.charts

import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.ColumnCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.LineCartesianLayerMarkerTarget
import java.time.LocalDate
import java.util.Locale

/** Builds the scrub label from the target entry and the start day carried by the model being drawn, never blank. */
internal fun scrubFormatter(formatValue: (Double) -> String, locale: Locale) = DefaultCartesianMarker.ValueFormatter { context, targets ->
    val target = targets.firstOrNull()
    val value = target?.let(::markedValue)
    val start = context.model.extraStore.getOrNull(StartDayKey)
    if (target == null || value == null || start == null) {
        ChartText.NO_DATA_MARK
    } else {
        ChartText.scrub(ChartPoint(LocalDate.ofEpochDay(start + target.x.toLong()), value), formatValue, locale)
    }
}

private fun markedValue(target: CartesianMarker.Target): Double? = when (target) {
    is LineCartesianLayerMarkerTarget -> target.points.firstOrNull()?.entry?.y
    is ColumnCartesianLayerMarkerTarget -> target.columns.firstOrNull()?.entry?.y
    else -> null
}
