package dev.baker272.vitals.core.designsystem.motion

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CountUpTextTest {
    @Test
    fun finalProgressReturnsTheOriginalText() {
        listOf("7,420", "7 h 42 min", "5.1", "96", "62 to 118").forEach { assertThat(countUpText(it, 1f)).isEqualTo(it) }
    }

    @Test
    fun startingProgressShowsZeros() {
        assertThat(countUpText("7,420", 0f)).isEqualTo("0")
        assertThat(countUpText("5.1", 0f)).isEqualTo("0.0")
        assertThat(countUpText("7 h 42 min", 0f)).isEqualTo("0 h 0 min")
    }

    @Test
    fun midwayKeepsSeparatorsAndDecimals() {
        assertThat(countUpText("8,000", 0.5f)).isEqualTo("4,000")
        assertThat(countUpText("5.0", 0.5f)).isEqualTo("2.5")
    }
}
