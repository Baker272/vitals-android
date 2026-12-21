package dev.baker272.vitals.data.repository

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SyncStatus
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PullRefreshTest {
    private class FakeRepository : HealthRepository {
        val status = MutableStateFlow<SyncStatus>(SyncStatus.Idle(null))
        var requests = 0

        override val syncStatus: Flow<SyncStatus> = status

        override suspend fun requestSync() {
            requests++
        }

        override fun observeDailySeries(metric: MetricId, days: ClosedRange<LocalDate>) =
            emptyFlow<dev.baker272.vitals.core.model.DailySeries>()

        override fun observeMeasurements(metric: MetricId, days: ClosedRange<LocalDate>) =
            emptyFlow<List<dev.baker272.vitals.core.model.Measurement>>()

        override fun observeSleepSessions(days: ClosedRange<LocalDate>) = emptyFlow<List<dev.baker272.vitals.core.model.SleepSession>>()

        override fun observeWorkouts(days: ClosedRange<LocalDate>) = emptyFlow<List<dev.baker272.vitals.core.model.WorkoutSession>>()

        override fun observeAvailability() = flowOf(emptyMap<MetricId, MetricAvailability>())

        override fun observeWorkoutsAllowed() = flowOf(true)

        override fun observeDiagnostics() = emptyFlow<List<dev.baker272.vitals.core.model.RecordDiagnostics>>()
    }

    @Test
    fun staysRefreshingUntilTheSyncEnds() = runTest {
        val repo = FakeRepository()
        val pull = PullRefresh(repo, TestScope(testScheduler))
        pull.refresh()
        advanceTimeBy(100)
        assertThat(pull.isRefreshing.value).isTrue()
        repo.status.value = SyncStatus.Running(null)
        advanceTimeBy(100)
        assertThat(pull.isRefreshing.value).isTrue()
        repo.status.value = SyncStatus.Idle(null)
        advanceUntilIdle()
        assertThat(pull.isRefreshing.value).isFalse()
        assertThat(repo.requests).isEqualTo(1)
    }

    @Test
    fun stopsWaitingWhenNoSyncStarts() = runTest {
        val repo = FakeRepository()
        val pull = PullRefresh(repo, TestScope(testScheduler))
        pull.refresh()
        advanceUntilIdle()
        assertThat(pull.isRefreshing.value).isFalse()
    }

    @Test
    fun ignoresAPullWhileOneIsRunning() = runTest {
        val repo = FakeRepository()
        val pull = PullRefresh(repo, TestScope(testScheduler))
        pull.refresh()
        pull.refresh()
        advanceUntilIdle()
        assertThat(repo.requests).isEqualTo(1)
    }

    @Test
    fun aFailedSyncAlsoEndsTheRefresh() = runTest {
        val repo = FakeRepository()
        val pull = PullRefresh(repo, TestScope(testScheduler))
        pull.refresh()
        repo.status.value = SyncStatus.Running(null)
        advanceTimeBy(100)
        repo.status.value = SyncStatus.Failed(null, dev.baker272.vitals.core.model.SyncFailure.UNKNOWN)
        advanceUntilIdle()
        assertThat(pull.isRefreshing.value).isFalse()
    }
}
