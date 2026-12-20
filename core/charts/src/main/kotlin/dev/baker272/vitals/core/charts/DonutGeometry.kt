package dev.baker272.vitals.core.charts

import kotlin.math.atan2
import kotlin.math.hypot

/** How strongly a slice is drawn. Neutral by design: [DRIFT] is the calm violet, never a warning color. */
enum class DonutTone { QUIET, SOFT, MID, STRONG, DRIFT }

/**
 * One slice of a donut: what it is called, how big it is, and the text shown for it. [value] is in any common unit.
 * [tone] picks its color from the theme.
 */
data class DonutSlice(val label: String, val value: Double, val valueText: String, val tone: DonutTone = DonutTone.MID) {
    init {
        require(value.isFinite() && value >= 0.0) { "value must be finite and not negative" }
    }
}

/** Where one slice sits on the ring, in degrees clockwise from twelve o'clock. */
data class DonutArc(val index: Int, val startDegrees: Float, val sweepDegrees: Float)

/** Pure geometry for the donut and the usual ring, so it is unit tested without a screen. */
object DonutGeometry {
    private const val FULL_TURN = 360f
    private const val GAP_DEGREES = 2f
    private const val MIN_SWEEP = 0.5f

    /**
     * Lays [slices] around the ring in order, clockwise from the top. Empty slices get no arc. When more than one slice
     * has size, a small gap separates neighbours and is taken out of the slices, so the ring always totals one turn.
     */
    fun arcs(slices: List<DonutSlice>): List<DonutArc> {
        val total = slices.sumOf { it.value }
        val present = slices.count { it.value > 0.0 }
        if (total <= 0.0) return emptyList()
        val gap = if (present > 1) GAP_DEGREES else 0f
        var start = 0f
        return slices.mapIndexedNotNull { i, slice ->
            if (slice.value <= 0.0) return@mapIndexedNotNull null
            val share = (slice.value / total).toFloat() * FULL_TURN
            val arc = DonutArc(i, start + gap / 2, (share - gap).coerceAtLeast(MIN_SWEEP))
            start += share
            arc
        }
    }

    /** Index of the slice under a touch at ([x], [y]) relative to the centre, or null for the hole or outside the ring. */
    fun sliceAt(x: Float, y: Float, innerRadius: Float, outerRadius: Float, arcs: List<DonutArc>): Int? {
        val distance = hypot(x, y)
        if (distance < innerRadius || distance > outerRadius) return null
        var degrees = Math.toDegrees(atan2(x, -y).toDouble()).toFloat()
        if (degrees < 0f) degrees += FULL_TURN
        return arcs.firstOrNull { arc ->
            val edge = arc.startDegrees + arc.sweepDegrees
            degrees >= arc.startDegrees - GAP_DEGREES && degrees <= edge + GAP_DEGREES
        }?.index
    }

    /**
     * Fractions of the ring, from 0.0 to 1.0, for [UsualRing]: where today's value ends and where the usual range starts
     * and ends. The scale is a little above the largest of the three so nothing touches the end of the ring.
     */
    fun ringFractions(value: Double, usualLow: Double, usualHigh: Double): RingFractions {
        val scale = maxOf(value, usualHigh, usualLow, Double.MIN_VALUE) * RING_HEADROOM
        return RingFractions(
            value = (value / scale).toFloat().coerceIn(0f, 1f),
            usualStart = (usualLow / scale).toFloat().coerceIn(0f, 1f),
            usualEnd = (usualHigh / scale).toFloat().coerceIn(0f, 1f)
        )
    }

    /** Degrees to draw for a ring fraction. */
    fun degrees(fraction: Float): Float = fraction * FULL_TURN

    private const val RING_HEADROOM = 1.2
}

/** Ring positions as fractions of one turn. */
data class RingFractions(val value: Float, val usualStart: Float, val usualEnd: Float)
