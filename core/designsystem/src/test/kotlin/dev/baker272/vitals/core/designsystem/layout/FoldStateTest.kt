package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FoldStateTest {
    private val flatSlab = FoldState.Flat
    private val bounds = Rect(0f, 1000f, 2000f, 1020f)

    private fun hinge(vertical: Boolean = false, halfOpened: Boolean = false, separating: Boolean = false, occluding: Boolean = false) =
        Hinge(bounds, vertical, halfOpened, separating, occluding)

    @Test
    fun slabHasNoHingesAndIsNotTabletop() {
        assertThat(flatSlab.isTabletop).isFalse()
        assertThat(flatSlab.verticalHinge).isNull()
        assertThat(flatSlab.horizontalHinge).isNull()
    }

    @Test
    fun halfOpenedHorizontalSeparatingHingeIsTabletop() {
        val state = FoldState(listOf(hinge(halfOpened = true, separating = true)))
        assertThat(state.isTabletop).isTrue()
        assertThat(state.horizontalHinge).isNotNull()
    }

    @Test
    fun flatFoldedOpenDeviceIsNotTabletopButKeepsHingeToAvoid() {
        val state = FoldState(listOf(hinge(halfOpened = false, separating = true)))
        assertThat(state.isTabletop).isFalse()
        assertThat(state.horizontalHinge).isNotNull()
    }

    @Test
    fun verticalHalfOpenedIsBookPostureNotTabletop() {
        val state = FoldState(listOf(hinge(vertical = true, halfOpened = true, separating = true)))
        assertThat(state.isTabletop).isFalse()
        assertThat(state.verticalHinge).isNotNull()
        assertThat(state.horizontalHinge).isNull()
    }

    @Test
    fun occludingHingeMustBeAvoidedEvenWhenNotSeparating() {
        val state = FoldState(listOf(hinge(vertical = true, occluding = true)))
        assertThat(state.verticalHinge).isNotNull()
    }

    @Test
    fun hingeThatNeitherSeparatesNorOccludesIsIgnored() {
        val state = FoldState(listOf(hinge(vertical = true)))
        assertThat(state.verticalHinge).isNull()
        assertThat(state.isTabletop).isFalse()
    }

    @Test
    fun hingeOffsetSubtractsLayoutOriginAndNeverGoesNegative() {
        assertThat(hingeOffsetFromLayout(hingeEdge = 1000f, layoutOrigin = 160f)).isEqualTo(840f)
        assertThat(hingeOffsetFromLayout(hingeEdge = 100f, layoutOrigin = 160f)).isEqualTo(0f)
    }
}
