package dev.baker272.vitals.core.designsystem.component

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PeriodPagingTest {
    @Test
    fun aLongDragRightGoesToThePreviousPeriod() = assertThat(pageDirection(200f, 100f)).isEqualTo(-1)

    @Test
    fun aLongDragLeftGoesToTheNextPeriod() = assertThat(pageDirection(-200f, 100f)).isEqualTo(1)

    @Test
    fun aShortDragDoesNotPage() {
        assertThat(pageDirection(99f, 100f)).isEqualTo(0)
        assertThat(pageDirection(-99f, 100f)).isEqualTo(0)
    }
}
