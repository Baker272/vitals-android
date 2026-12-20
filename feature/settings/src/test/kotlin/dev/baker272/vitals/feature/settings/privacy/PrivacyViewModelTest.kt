package dev.baker272.vitals.feature.settings.privacy

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.testing.FakeHealthRepository
import dev.baker272.vitals.feature.settings.samsung.SamsungHealthGateway
import dev.baker272.vitals.feature.settings.samsung.SamsungHealthStatus
import org.junit.Test

class PrivacyViewModelTest {
    private class Gateway(override val bodyHistoryEnabled: Boolean) : SamsungHealthGateway {
        override suspend fun status() = SamsungHealthStatus.NOT_CONNECTED

        override suspend fun requestAccess(activity: Activity) = SamsungHealthStatus.NOT_CONNECTED
    }

    private fun repository(extra: Set<MetricId>) = FakeHealthRepository().also { it.extraMetrics = extra }

    @Test
    fun `shows nothing about Samsung in a build without Tier 2, whatever the history switch says`() {
        val vm = PrivacyViewModel(repository(emptySet()), Gateway(bodyHistoryEnabled = true))

        assertThat(vm.samsungShown).isFalse()
        assertThat(vm.historyShown).isFalse()
    }

    @Test
    fun `shows the Samsung reads but not the history line while the history switch is off`() {
        val vm = PrivacyViewModel(repository(setOf(MetricId.SKIN_TEMPERATURE)), Gateway(bodyHistoryEnabled = false))

        assertThat(vm.samsungShown).isTrue()
        assertThat(vm.historyShown).isFalse()
    }

    @Test
    fun `shows the history line only with Tier 2 and the history switch both on`() {
        val vm = PrivacyViewModel(repository(setOf(MetricId.SKIN_TEMPERATURE)), Gateway(bodyHistoryEnabled = true))

        assertThat(vm.historyShown).isTrue()
    }
}
