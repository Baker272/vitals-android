package dev.baker272.vitals.data.samsunghealth

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SamsungHealthGateTest {
    private var created = 0
    private val real =
        object : SamsungHealthSource by NoOpSamsungHealthSource(SamsungHealthAvailability.DISABLED) {
            override suspend fun availability() = SamsungHealthAvailability.AVAILABLE
        }

    private fun select(enabled: Boolean, sdkPresent: Boolean) = SamsungHealthModule.select(enabled, sdkPresent) {
        created++
        real
    }

    @Test
    fun switchedOffNeverCreatesTheSdkSourceEvenWhenBuiltIn() = runTest {
        assertThat(select(enabled = false, sdkPresent = true).availability()).isEqualTo(SamsungHealthAvailability.DISABLED)
        assertThat(select(enabled = false, sdkPresent = false).availability()).isEqualTo(SamsungHealthAvailability.DISABLED)
        assertThat(created).isEqualTo(0)
    }

    @Test
    fun switchedOnWithoutTheSdkIsNotBuilt() = runTest {
        assertThat(select(enabled = true, sdkPresent = false).availability()).isEqualTo(SamsungHealthAvailability.NOT_BUILT)
        assertThat(created).isEqualTo(0)
    }

    @Test
    fun switchedOnWithTheSdkUsesIt() = runTest {
        assertThat(select(enabled = true, sdkPresent = true)).isSameInstanceAs(real)
        assertThat(created).isEqualTo(1)
    }

    @Test
    fun withoutTheSdkTheTierStaysOff() {
        // The switch is on after the owner's decision card, but public CI never has the SDK, so nothing runs there.
        if (!BuildConfig.SAMSUNG_SDK_PRESENT) assertThat(SamsungTier.enabled).isFalse()
        assertThat(SamsungTier.enabled).isEqualTo(BuildConfig.SAMSUNG_HEALTH_ENABLED && BuildConfig.SAMSUNG_SDK_PRESENT)
    }

    @Test
    fun withoutTheSdkTheNoOpSourceIsCompiledIn() = runTest {
        if (!BuildConfig.SAMSUNG_SDK_PRESENT) {
            // Unit tests run on stub android.jar with default values, so a bare wrapper is enough.
            assertThat(
                SamsungSdk.create(android.content.ContextWrapper(null)).availability()
            ).isEqualTo(SamsungHealthAvailability.NOT_BUILT)
        }
    }
}
