package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.window.layout.DisplayFeature
import androidx.window.layout.FoldingFeature

/**
 * One fold or hinge reported by the window manager, in window coordinates.
 *
 * @property isHalfOpened the device is bent, as opposed to flat.
 * @property isSeparating the fold splits the window into two logical areas.
 * @property isOccluding the fold hides content under it.
 */
@Immutable
data class Hinge(
    val bounds: Rect,
    val isVertical: Boolean,
    val isHalfOpened: Boolean,
    val isSeparating: Boolean,
    val isOccluding: Boolean
) {
    /** True when content must be kept off this hinge. */
    val avoidsContent: Boolean get() = isSeparating || isOccluding
}

/** Fold information for the current window. Built from [FoldingFeature]s, so it is decided by posture, never by model. */
@Immutable
data class FoldState(val hinges: List<Hinge> = emptyList()) {
    /** The first vertical hinge content must avoid, which splits the window into left and right. */
    val verticalHinge: Hinge? get() = hinges.firstOrNull { it.isVertical && it.avoidsContent }

    /** The first horizontal hinge content must avoid, which splits the window into top and bottom. */
    val horizontalHinge: Hinge? get() = hinges.firstOrNull { !it.isVertical && it.avoidsContent }

    /** Half-folded with the hinge running across the window: chart above, controls below. */
    val isTabletop: Boolean get() = hinges.any { it.isHalfOpened && !it.isVertical && it.isSeparating }

    companion object {
        /** No fold: a flat window. */
        val Flat = FoldState()
    }
}

/** Maps window manager display features to a [FoldState]. Features that are not folds are ignored. */
fun foldStateOf(features: List<DisplayFeature>): FoldState = FoldState(
    features.filterIsInstance<FoldingFeature>().map { feature ->
        val bounds = feature.bounds
        Hinge(
            bounds = Rect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat()),
            isVertical = feature.orientation == FoldingFeature.Orientation.VERTICAL,
            isHalfOpened = feature.state == FoldingFeature.State.HALF_OPENED,
            isSeparating = feature.isSeparating,
            isOccluding = feature.occlusionType == FoldingFeature.OcclusionType.FULL
        )
    }
)

/**
 * Distance from a layout's own start edge to a hinge edge. Hinge bounds are in window coordinates, so a layout that
 * sits under a top bar, insets or a navigation rail subtracts its own window [layoutOrigin]. Never negative.
 */
internal fun hingeOffsetFromLayout(hingeEdge: Float, layoutOrigin: Float): Float = (hingeEdge - layoutOrigin).coerceAtLeast(0f)
