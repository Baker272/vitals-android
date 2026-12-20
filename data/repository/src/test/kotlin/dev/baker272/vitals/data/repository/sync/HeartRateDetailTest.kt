package dev.baker272.vitals.data.repository.sync

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.testing.SyntheticDatasets
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Test

class HeartRateDetailTest {
    private val offset = ZoneOffset.ofHours(-5)
    private val day = LocalDate.of(2030, 1, 10)
    private val dayStart = day.atStartOfDay().toInstant(offset)

    private fun sample(secondsIntoDay: Long, bpm: Double): Measurement {
        val t = RecordTime(dayStart.plusSeconds(secondsIntoDay), offset)
        return Measurement("hr#$secondsIntoDay", MetricId.HEART_RATE, t, t, bpm, SyntheticDatasets.WATCH)
    }

    private fun histogram(samples: List<Measurement>, days: ClosedRange<LocalDate> = day..day) =
        HeartRateDetail.dailyHistogram("src", samples, days).associate { (it.localEpochDay to it.bucketBpm) to it.seconds }

    @Test
    fun bucketsAreFiveBpmWideAndClampedAtTheEdges() {
        assertThat(HeartRateDetail.bucketOf(72.9)).isEqualTo(70)
        assertThat(HeartRateDetail.bucketOf(75.0)).isEqualTo(75)
        assertThat(HeartRateDetail.bucketOf(12.0)).isEqualTo(30)
        assertThat(HeartRateDetail.bucketOf(240.0)).isEqualTo(225)
    }

    @Test
    fun eachSampleCountsUntilTheNextCappedAtAMinute() {
        val rows = histogram(listOf(sample(0, 70.0), sample(20, 70.0), sample(1000, 90.0)))
        val epochDay = day.toEpochDay()
        // 20 s until the second sample, then the 980 s gap is capped at 60 s, and the last sample counts 60 s.
        assertThat(rows).containsExactly((epochDay to 70), 80L, (epochDay to 90), 60L)
    }

    @Test
    fun outOfRangeReadingsLandInTheEdgeBucketsAndBadValuesAreSkipped() {
        val rows = histogram(listOf(sample(0, 20.0), sample(60, 250.0), sample(120, 0.0)))
        val epochDay = day.toEpochDay()
        assertThat(rows).containsExactly((epochDay to 30), 60L, (epochDay to 225), 60L)
    }

    @Test
    fun samplesOutsideTheRequestedDaysAreLeftOut() {
        val rows = histogram(listOf(sample(-30, 60.0), sample(0, 70.0)))
        assertThat(rows.keys).containsExactly(day.toEpochDay() to 70)
    }

    @Test
    fun workoutBinsAverageTenSecondStepsAndLeaveGaps() {
        val span = WorkoutSpan("w", dayStart.plusSeconds(100), dayStart.plusSeconds(200))
        val samples = listOf(sample(99, 80.0), sample(100, 100.0), sample(105, 110.0), sample(150, 120.0), sample(200, 130.0))
        val bins = HeartRateDetail.workoutBins(listOf(span), samples)
        assertThat(bins.map { it.offsetSeconds to it.bpm }).containsExactly(0 to 105.0, 50 to 120.0).inOrder()
        assertThat(bins.map { it.workoutId }.toSet()).containsExactly("w")
    }

    @Test
    fun noSamplesMeansNoBins() {
        val span = WorkoutSpan("w", Instant.EPOCH, Instant.EPOCH.plusSeconds(60))
        assertThat(HeartRateDetail.workoutBins(listOf(span), emptyList())).isEmpty()
    }
}
