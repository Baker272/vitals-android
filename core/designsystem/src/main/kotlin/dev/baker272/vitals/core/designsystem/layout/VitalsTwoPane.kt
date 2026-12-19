package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Two side-by-side panes that never put content under a vertical hinge.
 *
 * With a vertical hinge the panes sit either side of it. Otherwise [first] takes [firstFraction] of the width.
 * The hinge position is measured from this layout's own start edge, so a navigation rail or insets beside it are fine.
 */
@Composable
fun VitalsTwoPane(
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    firstFraction: Float = 0.4f
) {
    val hinge = rememberFoldState().verticalHinge?.bounds
    var originX by remember { mutableFloatStateOf(0f) }
    val positioned = Modifier.onGloballyPositioned { originX = it.positionInWindow().x }
    val density = LocalDensity.current
    if (hinge == null) {
        Row(modifier.fillMaxSize().then(positioned)) {
            Box(Modifier.weight(firstFraction).fillMaxHeight()) { first() }
            Box(Modifier.weight(1f - firstFraction).fillMaxHeight()) { second() }
        }
    } else {
        val firstWidth = with(density) { hingeOffsetFromLayout(hinge.left, originX).toDp() }
        val gap = with(density) { hinge.width.toDp() }
        Row(modifier.fillMaxSize().then(positioned)) {
            Box(Modifier.width(firstWidth).fillMaxHeight()) { first() }
            Box(Modifier.width(gap.coerceAtLeast(0.dp)))
            Box(Modifier.weight(1f).fillMaxHeight()) { second() }
        }
    }
}
