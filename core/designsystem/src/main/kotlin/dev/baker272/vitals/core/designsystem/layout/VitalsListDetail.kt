package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * List-detail layout. Unfolded shows both panes. Folded shows one pane at a time: the detail when [showDetail] is true,
 * otherwise the list. Keep [showDetail] in saved state so fold, unfold and rotation do not lose the selection.
 */
@Composable
fun VitalsListDetail(showDetail: Boolean, list: @Composable () -> Unit, detail: @Composable () -> Unit, modifier: Modifier = Modifier) {
    if (isExpandedWidth()) {
        VitalsTwoPane(first = list, second = detail, modifier = modifier)
    } else if (showDetail) {
        detail()
    } else {
        list()
    }
}
