package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity

/**
 * Chart-over-controls layout for metric and workout detail. In tabletop posture [top] fills the upper half above the
 * hinge and [bottom] fills the lower half. In every other posture both stack in one scrolling column.
 */
@Composable
fun VitalsTabletopLayout(top: @Composable () -> Unit, bottom: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val fold = rememberFoldState()
    val hinge = fold.horizontalHinge?.bounds
    if (fold.isTabletop && hinge != null) {
        val topHeight = with(LocalDensity.current) { hinge.top.toDp() }
        Column(modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(topHeight)) { top() }
            Box(Modifier.fillMaxWidth().weight(1f)) { bottom() }
        }
    } else {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            top()
            bottom()
        }
    }
}
