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
    fun thisBuildIsGatedOff() {
        // The capability ships switched off (AGENTS.md section 9). Public CI also never has the SDK.
        assertThat(BuildConfig.SAMSUNG_HEALTH_ENABLED).isFalse()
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
