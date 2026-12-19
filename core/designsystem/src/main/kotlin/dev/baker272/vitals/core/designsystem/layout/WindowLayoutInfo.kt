package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.window.core.layout.WindowSizeClass
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.map

/**
 * True when the window is wide enough for the unfolded layout: a navigation rail, card grid and list-detail.
 * Decided by window size class only, never by device model.
 */
@Composable
fun isExpandedWidth(): Boolean =
    currentWindowAdaptiveInfoV2().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/** Live fold state of this window, from the window manager's [androidx.window.layout.FoldingFeature]s. */
@Composable
fun rememberFoldState(): FoldState {
    val context = LocalContext.current
    val flow = remember(context) {
        WindowInfoTracker.getOrCreate(context).windowLayoutInfo(context).map { foldStateOf(it.displayFeatures) }
    }
    return flow.collectAsState(FoldState.Flat).value
}

/** True when the device is half-folded flat on a table, with the hinge running across the window. */
@Composable
fun isTabletop(): Boolean = rememberFoldState().isTabletop

/** Window-relative bounds of every hinge that separates or occludes content. Empty when flat or on a slab. */
@Composable
fun hingeBounds(): List<Rect> = rememberFoldState().hinges.filter { it.avoidsContent }.map { it.bounds }
