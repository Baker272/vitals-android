package dev.baker272.vitals.data.repository.sync

import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SyncFailure
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the sync is doing right now. "Last updated" comes from the cache, not from here. */
sealed interface RunState {
    /** No sync is running and the last one succeeded, or none has run in this process. */
    data object Idle : RunState

    /** A sync is running. */
    data object Running : RunState

    /** The last sync in this process failed. */
    data class Failed(val reason: SyncFailure) : RunState
}

/**
 * Runs [HealthSyncer] one call at a time and publishes what the UI needs around it: the run state, the source's
 * availability, the granted metrics and workout access. A second call while one runs waits and then returns the fresh outcome.
 */
class SyncRunner(private val source: HealthSource, private val syncer: HealthSyncer) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow<RunState>(RunState.Idle)
    private val _availability = MutableStateFlow<SourceAvailability?>(null)
    private val _granted = MutableStateFlow<Set<MetricId>?>(null)
    private val _workoutsGranted = MutableStateFlow<Boolean?>(null)

    /** Current run state. */
    val state: StateFlow<RunState> = _state.asStateFlow()

    /** Availability seen at the last check, or null before the first one. */
    val availability: StateFlow<SourceAvailability?> = _availability.asStateFlow()

    /** Metrics granted at the last check, or null before the first one. */
    val granted: StateFlow<Set<MetricId>?> = _granted.asStateFlow()

    /** Whether workouts may be read at the last check, or null before the first one. */
    val workoutsGranted: StateFlow<Boolean?> = _workoutsGranted.asStateFlow()

    /** Re-reads availability and granted metrics without syncing, for example when the app returns to the foreground. */
    suspend fun refreshAccess() {
        val availability = source.availability()
        _availability.value = availability
        val readable = availability == SourceAvailability.AVAILABLE
        _granted.value = if (readable) source.grantedMetrics() else emptySet()
        _workoutsGranted.value = readable && source.workoutsGranted()
    }

    /** Runs [block] while no sync can run, after any sync already running has finished. */
    suspend fun <T> exclusive(block: suspend () -> T): T = mutex.withLock { block() }

    /** Runs one sync. Never throws except for cancellation, which leaves the state [RunState.Idle]. */
    @Suppress("TooGenericExceptionCaught") // Access checks fail calmly, like the syncer's own calls.
    suspend fun run(): SyncOutcome = mutex.withLock {
        _state.value = RunState.Running
        var outcome: SyncOutcome? = null
        try {
            outcome =
                try {
                    refreshAccess()
                    syncer.sync()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: SecurityException) {
                    SyncOutcome.Failure(SyncFailure.PERMISSION_REVOKED)
                } catch (_: Exception) {
                    SyncOutcome.Failure(SyncFailure.UNKNOWN)
                }
            outcome
        } finally {
            _state.value =
                when (outcome) {
                    null, is SyncOutcome.Success -> RunState.Idle
                    is SyncOutcome.Failure -> RunState.Failed(outcome.reason)
                }
        }
    }
}
