package dev.baker272.vitals.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppLockGateTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var prompts = 0
    private var pending: ((Boolean) -> Unit)? = null
    private var changingConfigurations = false

    private fun show(passes: Boolean = true) {
        composeRule.setContent {
            AppLockGate(
                lockEnabled = true,
                authenticate = { onResult ->
                    prompts++
                    onResult(passes)
                },
                isChangingConfigurations = { changingConfigurations }
            ) { Text("secret") }
        }
        composeRule.waitForIdle()
    }

    private fun leaveAndReturn() {
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
    }

    @Test
    fun `a passed prompt unlocks once and does not ask again`() {
        show()

        composeRule.onNodeWithText("secret").assertExists()
        assertThat(prompts).isEqualTo(1)
    }

    @Test
    fun `a failed prompt stays locked and does not loop`() {
        show(passes = false)

        composeRule.onNodeWithText("secret").assertDoesNotExist()
        assertThat(prompts).isEqualTo(1)
    }

    @Test
    fun `leaving the app locks it again`() {
        show()

        leaveAndReturn()

        assertThat(prompts).isEqualTo(2)
        composeRule.onNodeWithText("secret").assertExists()
    }

    @Test
    fun `a configuration change does not lock the app`() {
        show()
        changingConfigurations = true

        leaveAndReturn()

        assertThat(prompts).isEqualTo(1)
        composeRule.onNodeWithText("secret").assertExists()
    }

    @Test
    fun `recreating the activity during a pending prompt asks again and can unlock`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            AppLockGate(
                lockEnabled = true,
                authenticate = { onResult ->
                    prompts++
                    pending = onResult
                },
                isChangingConfigurations = { true }
            ) { Text("secret") }
        }
        composeRule.waitForIdle()
        assertThat(prompts).isEqualTo(1)

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertThat(prompts).isEqualTo(2)
        pending?.invoke(true)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("secret").assertExists()
    }
}
