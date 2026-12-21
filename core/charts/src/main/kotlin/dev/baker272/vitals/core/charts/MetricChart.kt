package dev.baker272.vitals.core.charts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.Scroll
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.ColumnCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.LineCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.model.ChartKind
import dev.baker272.vitals.core.model.MetricDescriptor
import dev.baker272.vitals.core.model.MetricUnit
import java.time.LocalDate
import java.util.Locale

private val DefaultChartHeight: Dp = 220.dp

/** Epoch day of the first point, stored in the model so axis and marker labels always match the model being drawn. */
private const val BAND_MAX_ALPHA = 0.3f
internal val StartDayKey = ExtraStore.Key<Long>()
private val TickStepKey = ExtraStore.Key<Double>()
private val AxisMinKey = ExtraStore.Key<Double>()
private val AxisMaxKey = ExtraStore.Key<Double>()
private val BandKey = ExtraStore.Key<UsualRange>()
private val BAR_WIDTH: Dp = 6.dp
private val POINT_SIZE: Dp = 6.dp
private const val GAP_LABEL = "No data in this period"

/**
 * Chart for one metric's daily series, shaped by [MetricDescriptor.chartKind]: bars for totals, a line for readings.
 *
 * - Days with no value are gaps. Lines are drawn per run of present days, bars are simply absent.
 * - The usual range, when given, is a quiet band behind the data.
 * - Pressing and dragging shows the day and its value in human-readable units.
 * - The whole chart is one TalkBack node carrying [ChartText.summary].
 *
 * Values in [data] are in the metric's internal unit. [formatValue] converts and formats them for display, so unit
 * handling stays with the caller.
 */
@Composable
fun MetricChart(
    descriptor: MetricDescriptor,
    data: ChartData,
    formatValue: (Double) -> String,
    modifier: Modifier = Modifier,
    locale: Locale = Locale.getDefault(),
    hue: MetricHue = MetricHue.STEPS
) {
    // Callers usually pass a fresh lambda on every recomposition. Keying chart objects on it would rebuild the chart, its
    // axes and its marker each time, so everything below sees one stable function that forwards to the latest lambda.
    val latestFormat by rememberUpdatedState(formatValue)
    val format = remember { { value: Double -> latestFormat(value) } }
    val summary = remember(descriptor.label, data, formatValue, locale) {
        ChartText.summary(descriptor.label, data, formatValue, locale)
    }
    val sized = modifier.fillMaxWidth().height(DefaultChartHeight)
    if (data.presentValues.isEmpty()) {
        Box(sized.clearAndSetSemantics { contentDescription = summary }, contentAlignment = Alignment.Center) {
            Text(
                GAP_LABEL,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }
    val useBars = descriptor.chartKind == ChartKind.BAR
    val producer = rememberChartModel(data, useBars, descriptor.unit)
    val color = VitalsTheme.colors.hue(hue)
    val labelStyle = TextStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val axisLabel = rememberTextComponent(labelStyle)
    val chart = rememberCartesianChart(
        if (useBars) rememberBarLayer(color) else rememberLineLayer(color),
        startAxis = VerticalAxis.rememberStart(
            label = axisLabel,
            valueFormatter = remember(format) { CartesianValueFormatter { _, value, _ -> format(value) } },
            itemPlacer = remember { VerticalAxis.ItemPlacer.step(step = { it.getOrNull(TickStepKey) }) }
        ),
        bottomAxis = HorizontalAxis.rememberBottom(
            label = axisLabel,
            valueFormatter = remember(locale) {
                CartesianValueFormatter { context, value, _ ->
                    ChartText.dayAt(context.model.extraStore.getOrNull(StartDayKey), value, locale)
                }
            }
        ),
        marker = rememberScrubMarker(format, locale),
        markerController = rememberLongPressMarkerController(),
        decorations = listOf(rememberUsualRangeBand())
    )
    CartesianChartHost(
        chart = chart,
        modelProducer = producer,
        modifier = sized.chartSemantics(summary, data, format, locale),
        // Scrolling and zooming are off: the chart always fits its days, and a plain horizontal swipe is left for the parent to page.
        scrollState = rememberVicoScrollState(scrollEnabled = false, initialScroll = Scroll.Absolute.End),
        zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content)
    )
}

/** Feeds one series per run of present days, so a missing day is a gap in the line and an absent bar. */
@Composable
private fun rememberChartModel(data: ChartData, bars: Boolean, unit: MetricUnit): CartesianChartModelProducer {
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(data, bars, unit) {
        val segments = data.segments()
        producer.runTransaction {
            // Labels read the start day from the model being drawn, never from `data`, which may already be newer.
            extras {
                it[StartDayKey] = data.points.first().date.toEpochDay()
                val scale = data.axisScale(zeroBased = bars, steps = if (unit == MetricUnit.SECONDS) AxisScale.SECONDS_STEPS else null)
                it[TickStepKey] = scale.step
                it[AxisMinKey] = scale.min
                it[AxisMaxKey] = scale.max
                data.usualRange?.let { band -> it[BandKey] = band } ?: it.remove(BandKey)
            }
            if (bars) {
                columnModel { segments.forEachIndexed { i, s -> series(s.xs(), s.values, key = i) } }
            } else {
                lineModel { segments.forEachIndexed { i, s -> series(s.xs(), s.values, key = i) } }
            }
        }
    }
    return producer
}

private fun ChartSegment.xs(): List<Int> = values.indices.map { startIndex + it }

@Composable
private fun rememberBarLayer(color: Color): ColumnCartesianLayer = rememberColumnCartesianLayer(
    ColumnCartesianLayer.ColumnProvider.series(
        rememberLineComponent(Fill(color), BAR_WIDTH)
    ),
    rangeProvider = ExtrasRangeProvider
)

/**
 * The y range comes from the model being drawn, not from the data in this composition, so changing the range (Week to
 * Month) swaps only the model. The layers, axes and decorations stay the same objects and Vico does not rebuild the chart.
 */
private object ExtrasRangeProvider : CartesianLayerRangeProvider {
    override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore) = extraStore.getOrNull(AxisMinKey) ?: minY

    override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore) = extraStore.getOrNull(AxisMaxKey) ?: maxY
}

/** A dot on every point keeps a lone day, between two gaps, visible. */
@Composable
private fun rememberLineLayer(color: Color): LineCartesianLayer {
    val accent = Fill(color)
    return rememberLineCartesianLayer(
        lineProvider = LineCartesianLayer.LineProvider.series(
            LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(accent),
                pointProvider = LineCartesianLayer.PointProvider.single(
                    LineCartesianLayer.Point(rememberShapeComponent(accent), POINT_SIZE)
                )
            )
        ),
        rangeProvider = ExtrasRangeProvider
    )
}

@Composable
private fun rememberUsualRangeBand(): Decoration {
    // Capped so a band that is opaque in some palette still reads as a quiet backdrop and never as a block over the data.
    val color = VitalsTheme.colors.usualRangeBand
    val box = rememberShapeComponent(Fill(color.copy(alpha = color.alpha.coerceAtMost(BAND_MAX_ALPHA))))
    return remember(box) { UnderLayersBand(box) }
}

/** The usual range band, drawn under the layers so it can never cover a line or a bar. It reads its range from the model. */
private class UnderLayersBand(private val box: ShapeComponent) : Decoration {
    override fun drawUnderLayers(context: CartesianDrawingContext) {
        val range = context.model.extraStore.getOrNull(BandKey) ?: return
        with(context) {
            val y = ranges.getYRange(null)
            val top = layerBounds.bottom - ((range.high - y.minY) / y.length).toFloat() * layerBounds.height
            val bottom = layerBounds.bottom - ((range.low - y.minY) / y.length).toFloat() * layerBounds.height
            box.draw(context, layerBounds.left, top, layerBounds.right, bottom)
        }
    }

    override fun equals(other: Any?) = other is UnderLayersBand && box == other.box

    override fun hashCode() = box.hashCode()
}

@Composable
private fun rememberScrubMarker(formatValue: (Double) -> String, locale: Locale): CartesianMarker {
    val label = rememberTextComponent(TextStyle(color = MaterialTheme.colorScheme.onSurface))
    val valueFormatter = remember(formatValue, locale) { scrubFormatter(formatValue, locale) }
    return rememberDefaultCartesianMarker(label = label, valueFormatter = valueFormatter)
}

/**
 * One TalkBack node for the chart: the summary as its description, plus "Previous day" and "Next day" actions that move a
 * selection and announce it in words ("Tue 8 Dec, 7,420"). Touch scrubbing is unchanged; this is the non-touch route.
 */
@Composable
private fun Modifier.chartSemantics(summary: String, data: ChartData, formatValue: (Double) -> String, locale: Locale): Modifier {
    var selected by remember(data) { mutableStateOf<Int?>(null) }
    val last = data.points.lastIndex
    fun move(delta: Int): Boolean {
        selected = selected?.plus(delta)?.coerceIn(0, last) ?: last
        return true
    }
    val announcement = selected?.let { ChartText.spoken(data.points[it], formatValue, locale) }
    return clearAndSetSemantics {
        contentDescription = summary
        announcement?.let { stateDescription = it }
        customActions = listOf(
            CustomAccessibilityAction("Previous day") { move(-1) },
            CustomAccessibilityAction("Next day") { move(1) }
        )
    }
}
