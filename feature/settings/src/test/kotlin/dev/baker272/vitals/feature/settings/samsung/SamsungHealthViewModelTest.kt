package dev.baker272.vitals.feature.settings.samsung

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.testing.FakeHealthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SamsungHealthViewModelTest {
    private class FakeGateway(var current: SamsungHealthStatus, var afterRequest: SamsungHealthStatus) : SamsungHealthGateway {
        override val bodyHistoryEnabled = false
        var statusChecks = 0
        var requests = 0

        override suspend fun status(): SamsungHealthStatus {
            statusChecks++
            return current
        }

        override suspend fun requestAccess(activity: Activity): SamsungHealthStatus {
            requests++
            current = afterRequest
            return current
        }
    }

    private val activity: Activity = Robolectric.buildActivity(Activity::class.java).get()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun repository(extra: Set<MetricId>) = FakeHealthRepository().also { it.extraMetrics = extra }

    @Test
    fun `is hidden and never touches the gateway when the build has no Samsung metrics`() = runTest {
        val gateway = FakeGateway(SamsungHealthStatus.NOT_CONNECTED, SamsungHealthStatus.CONNECTED)
        val vm = SamsungHealthViewModel(gateway, repository(emptySet()))

        vm.refresh()
        vm.connect(activity)

        assertThat(vm.visible).isFalse()
        assertThat(gateway.statusChecks).isEqualTo(0)
        assertThat(gateway.requests).isEqualTo(0)
    }

    @Test
    fun `refresh reads the status without asking for access`() = runTest {
        val gateway = FakeGateway(SamsungHealthStatus.NOT_CONNECTED, SamsungHealthStatus.CONNECTED)
        val vm = SamsungHealthViewModel(gateway, repository(setOf(MetricId.SKIN_TEMPERATURE)))

        vm.refresh()

        assertThat(vm.visible).isTrue()
        assertThat(vm.uiState.value.status).isEqualTo(SamsungHealthStatus.NOT_CONNECTED)
        assertThat(gateway.requests).isEqualTo(0)
    }

    @Test
    fun `connecting that succeeds syncs once`() = runTest {
        val gateway = FakeGateway(SamsungHealthStatus.NOT_CONNECTED, SamsungHealthStatus.CONNECTED)
        val repository = repository(setOf(MetricId.SKIN_TEMPERATURE))
        val vm = SamsungHealthViewModel(gateway, repository)

        vm.connect(activity)

        assertThat(vm.uiState.value.status).isEqualTo(SamsungHealthStatus.CONNECTED)
        assertThat(repository.syncRequests).isEqualTo(1)
    }

    @Test
    fun `declining stays not connected and does not sync`() = runTest {
        val gateway = FakeGateway(SamsungHealthStatus.NOT_CONNECTED, SamsungHealthStatus.NOT_CONNECTED)
        val repository = repository(setOf(MetricId.SKIN_TEMPERATURE))
        val vm = SamsungHealthViewModel(gateway, repository)

        vm.connect(activity)

        assertThat(vm.uiState.value.status).isEqualTo(SamsungHealthStatus.NOT_CONNECTED)
        assertThat(repository.syncRequests).isEqualTo(0)
    }
}
