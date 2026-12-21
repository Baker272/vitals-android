package dev.baker272.vitals.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NavTransitionsTest {
    @Test
    fun everyTransitionIsInstantWhenAnimationsAreOff() {
        val transitions = NavTransitions(animated = false)
        assertThat(transitions.enter).isEqualTo(EnterTransition.None)
        assertThat(transitions.exit).isEqualTo(ExitTransition.None)
        assertThat(transitions.popEnter).isEqualTo(EnterTransition.None)
        assertThat(transitions.popExit).isEqualTo(ExitTransition.None)
    }

    @Test
    fun goingBackAnimatesTheLeavingScreenWhenAnimationsAreOn() {
        val transitions = NavTransitions(animated = true)
        assertThat(transitions.popExit).isNotEqualTo(ExitTransition.None)
        assertThat(transitions.popEnter).isNotEqualTo(EnterTransition.None)
    }
}
