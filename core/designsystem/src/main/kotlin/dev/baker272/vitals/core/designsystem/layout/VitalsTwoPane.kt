package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Two side-by-side panes that never put content under a vertical hinge.
 *
 * With a vertical hinge the panes sit either side of it. Otherwise [first] takes [firstFraction] of the width.
 * Assumes the layout spans the full window width, which is true for the app shell content area on the main display
 * only when no navigation rail is beside it, so callers inside a rail should pass the hinge-free fraction layout.
 */
@Composable
fun VitalsTwoPane(
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    firstFraction: Float = 0.4f
) {
    val hinge = hingeBounds().firstOrNull { it.height > it.width }
    val density = LocalDensity.current
    if (hinge == null) {
        Row(modifier.fillMaxSize()) {
            Box(Modifier.weight(firstFraction).fillMaxHeight()) { first() }
            Box(Modifier.weight(1f - firstFraction).fillMaxHeight()) { second() }
        }
    } else {
        val firstWidth = remember(hinge, density) { with(density) { hinge.left.toDp() } }
        val gap = remember(hinge, density) { with(density) { hinge.width.toDp() } }
        Row(modifier.fillMaxSize()) {
            Box(Modifier.width(firstWidth).fillMaxHeight()) { first() }
            Box(Modifier.width(gap.coerceAtLeast(0.dp)))
            Box(Modifier.weight(1f).fillMaxHeight()) { second() }
        }
    }
}
