package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.model.SyncStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val START_WAIT_MILLIS = 2_000L
private const val FINISH_WAIT_MILLIS = 30_000L

/**
 * State behind pull to refresh. [refresh] asks the repository for a sync and keeps [isRefreshing] up until it ends.
 * [HealthRepository.requestSync] only queues the work, so this waits briefly for the status to turn running and then for it
 * to leave running. Both waits are bounded, so a source that never reports back cannot keep the indicator up. Cached data is
 * never touched here, and a failed sync just ends the refresh: screens already show cached data with its last updated stamp.
 */
class PullRefresh(private val repository: HealthRepository, private val scope: CoroutineScope) {
    private val refreshing = MutableStateFlow(false)

    /** True while a pull to refresh is waiting on a sync. */
    val isRefreshing: StateFlow<Boolean> = refreshing.asStateFlow()

    /** Starts a sync unless one is already being waited on. */
    fun refresh() {
        if (!refreshing.compareAndSet(expect = false, update = true)) return
        scope.launch {
            try {
                repository.requestSync()
                val started = withTimeoutOrNull(START_WAIT_MILLIS) { repository.syncStatus.first { it is SyncStatus.Running } }
                if (started != null) withTimeoutOrNull(FINISH_WAIT_MILLIS) { repository.syncStatus.first { it !is SyncStatus.Running } }
            } finally {
                refreshing.value = false
            }
        }
    }
}
