package dev.baker272.vitals.feature.onboarding

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.datastore.OnboardingStore
import dev.baker272.vitals.core.testing.FakeHealthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private class FakeGateway(var status: HealthConnectStatus) : HealthConnectGateway {
        override fun status() = status

        override val readPermissions = setOf("read.steps", "read.sleep")

        override val permissionContract = object : ActivityResultContract<Set<String>, Set<String>>() {
            override fun createIntent(context: Context, input: Set<String>) = Intent()

            override fun parseResult(resultCode: Int, intent: Intent?) = emptySet<String>()
        }

        override fun updateIntents() = listOf(Intent(), Intent())
    }

    private class FakeStore(done: Boolean = false) : OnboardingStore {
        val done = MutableStateFlow(done)
        override val onboardingDone = this.done

        override suspend fun markOnboardingDone() {
            done.value = true
        }
    }

    private val repository = FakeHealthRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(gateway: FakeGateway, store: FakeStore = FakeStore()) = OnboardingViewModel(gateway, store, repository)

    @Test
    fun `available and first run shows the welcome`() = runTest {
        assertThat(viewModel(FakeGateway(HealthConnectStatus.AVAILABLE)).uiState.first()).isEqualTo(OnboardingUiState.Welcome)
    }

    @Test
    fun `available and already onboarded goes straight to the app`() = runTest {
        val model = viewModel(FakeGateway(HealthConnectStatus.AVAILABLE), FakeStore(done = true))
        assertThat(model.uiState.first()).isEqualTo(OnboardingUiState.Done)
    }

    @Test
    fun `update required shows the update screen even after onboarding`() = runTest {
        val model = viewModel(FakeGateway(HealthConnectStatus.UPDATE_REQUIRED), FakeStore(done = true))
        assertThat(model.uiState.first()).isEqualTo(OnboardingUiState.UpdateRequired)
    }

    @Test
    fun `unavailable shows the unavailable screen`() = runTest {
        assertThat(viewModel(FakeGateway(HealthConnectStatus.UNAVAILABLE)).uiState.first()).isEqualTo(OnboardingUiState.Unavailable)
    }

    @Test
    fun `coming back from an update moves on to the welcome`() = runTest {
        val gateway = FakeGateway(HealthConnectStatus.UPDATE_REQUIRED)
        val model = viewModel(gateway)
        gateway.status = HealthConnectStatus.AVAILABLE
        model.refresh()
        assertThat(model.uiState.first()).isEqualTo(OnboardingUiState.Welcome)
    }

    @Test
    fun `any permission result finishes onboarding, saves it and asks for a sync once`() = runTest {
        val store = FakeStore()
        val model = viewModel(FakeGateway(HealthConnectStatus.AVAILABLE), store)
        model.onPermissionResult()
        assertThat(model.uiState.first()).isEqualTo(OnboardingUiState.Done)
        assertThat(store.done.value).isTrue()
        assertThat(repository.syncRequests).isEqualTo(1)
    }

    @Test
    fun `a resume check after the result does not bring the welcome back`() = runTest {
        val store = FakeStore()
        val model = viewModel(FakeGateway(HealthConnectStatus.AVAILABLE), store)
        model.onPermissionResult()
        store.done.value = false
        model.refresh()
        assertThat(model.uiState.first()).isEqualTo(OnboardingUiState.Done)
    }

    @Test
    fun `the welcome asks for exactly the gateway permissions`() = runTest {
        val model = viewModel(FakeGateway(HealthConnectStatus.AVAILABLE))
        assertThat(model.readPermissions).containsExactly("read.steps", "read.sleep")
    }
}
