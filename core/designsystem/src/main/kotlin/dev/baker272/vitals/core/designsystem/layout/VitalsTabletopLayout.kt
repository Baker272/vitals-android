package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity

/**
 * Chart-over-controls layout for metric and workout detail. In tabletop posture [top] fills the area above the
 * hinge and [bottom] fills the area below it. In every other posture both stack in one scrolling column.
 * The hinge position is measured from this layout's own top edge, so it stays correct under a top bar or insets.
 */
@Composable
fun VitalsTabletopLayout(top: @Composable () -> Unit, bottom: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val fold = rememberFoldState()
    val hinge = fold.horizontalHinge?.bounds
    var originY by remember { mutableFloatStateOf(0f) }
    val positioned = Modifier.onGloballyPositioned { originY = it.positionInWindow().y }
    if (fold.isTabletop && hinge != null) {
        val topHeight = with(LocalDensity.current) { hingeOffsetFromLayout(hinge.top, originY).toDp() }
        Column(modifier.fillMaxSize().glassTopPadding().then(positioned)) {
            Box(Modifier.fillMaxWidth().height(topHeight)) { top() }
            Box(Modifier.fillMaxWidth().weight(1f)) { bottom() }
        }
    } else {
        Column(modifier.fillMaxSize().then(positioned).verticalScroll(rememberScrollState()).glassTopPadding().glassBarPadding()) {
            top()
            bottom()
        }
    }
}
