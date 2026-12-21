package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.baker272.vitals.core.designsystem.layout.glassTopInset

/**
 * Pull to refresh for a scrolling screen. The indicator stays until [refreshing] is false and sits below the top app bar on
 * pushed screens. A light tick marks the moment the pull is accepted. A failed refresh needs no UI here: the screen keeps
 * showing cached data with its "last updated" stamp.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshBox(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val state = rememberPullToRefreshState()
    val topInset = glassTopInset()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onRefresh()
        },
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = topInset)
            )
        }
    ) {
        Box { content() }
    }
}
