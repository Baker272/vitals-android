package dev.baker272.vitals.core.model

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.jupiter.api.Test

class HeartRateBandsTest {
    private val buckets = listOf(HeartRateBucket(55, 600), HeartRateBucket(95, 300), HeartRateBucket(170, 120), HeartRateBucket(225, 60))

    @Test
    fun withoutMaxHeartRateBandsArePlainBpmSteps() {
        val bands = HeartRateBands.split(buckets, maxHeartRate = null)
        assertThat(bands.map { it.zone }.toSet()).containsExactly(null)
        assertThat(bands.first().lowBpm).isNull()
        assertThat(bands.last().highBpm).isNull()
        assertThat(bands.associate { it.lowBpm to it.time.seconds }).containsAtLeast(null, 600L, 80, 300L, 160, 120L, 180, 60L)
        assertThat(bands.sumOf { it.time.seconds }).isEqualTo(1080L)
    }

    @Test
    fun withMaxHeartRateBandsAreFiveZonesPlusTimeBelow() {
        val bands = HeartRateBands.split(buckets, maxHeartRate = 190.0)
        assertThat(bands.map { it.zone }).containsExactly(null, 1, 2, 3, 4, 5).inOrder()
        assertThat(bands.map { it.lowBpm }).containsExactly(null, 95, 114, 133, 152, 171).inOrder()
        // 55 is below zone 1, 95..100 is zone 1, 170..175 (mid 172.5) is zone 5, and 225 is zone 5.
        assertThat(bands.map { it.time }).containsExactly(
            Duration.ofSeconds(600),
            Duration.ofSeconds(300),
            Duration.ZERO,
            Duration.ZERO,
            Duration.ZERO,
            Duration.ofSeconds(180)
        ).inOrder()
    }

    @Test
    fun nonPositiveMaxFallsBackToPlainBands() {
        assertThat(HeartRateBands.split(buckets, maxHeartRate = 0.0).all { it.zone == null }).isTrue()
    }
}
