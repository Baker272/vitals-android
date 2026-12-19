package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.window.core.layout.WindowSizeClass

/**
 * True when the window is wide enough for the unfolded layout: a navigation rail, card grid and list-detail.
 * Decided by window size class only, never by device model.
 */
@Composable
fun isExpandedWidth(): Boolean =
    currentWindowAdaptiveInfoV2().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/** True when the device is half-folded flat on a table, with the hinge running across the window. */
@Composable
fun isTabletop(): Boolean = currentWindowAdaptiveInfoV2().windowPosture.isTabletop

/** Window-relative bounds of every hinge or fold that separates or occludes content. Empty when flat or on a slab. */
@Composable
fun hingeBounds(): List<Rect> = currentWindowAdaptiveInfoV2().windowPosture.hingeList
    .filter { it.isSeparating || it.isOccluding }
    .map { it.bounds }
