package dev.baker272.vitals.core.model

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ModelTest {
    private val origin = DataOrigin("com.example.synthetic")

    private fun at(iso: String, offsetHours: Int = 0) = RecordTime(Instant.parse(iso), ZoneOffset.ofHours(offsetHours))

    @Test
    fun `catalog has exactly one descriptor per metric id`() {
        assertThat(MetricCatalog.all.map { it.id }).containsExactlyElementsIn(MetricId.entries)
        MetricId.entries.forEach { assertThat(MetricCatalog[it].id).isEqualTo(it) }
    }

    @Test
    fun `spot measurements use occasional baselines and continuous metrics use daily ones`() {
        MetricCatalog.all.forEach { descriptor ->
            val policy = descriptor.typicalRange as? TypicalRangePolicy.PersonalBaseline ?: return@forEach
            val expected = if (descriptor.chartKind == ChartKind.POINTS) ReadingCadence.OCCASIONAL else ReadingCadence.DAILY
            assertThat(policy.cadence).isEqualTo(expected)
            assertThat(policy.minimumHalfWidth).isGreaterThan(0.0)
            // A baseline must be reachable inside the 30 day default Health Connect read window.
            assertThat(policy.minimumDays).isAtMost(30)
        }
        assertThat(MetricCatalog[MetricId.HEART_RATE].typicalRange).isEqualTo(TypicalRangePolicy.None)
    }

    @Test
    fun `personal baseline rejects invalid settings`() {
        assertThrows(IllegalArgumentException::class.java) { TypicalRangePolicy.PersonalBaseline(0, 1) }
        assertThrows(IllegalArgumentException::class.java) { TypicalRangePolicy.PersonalBaseline(28, 29) }
        assertThrows(IllegalArgumentException::class.java) { TypicalRangePolicy.PersonalBaseline(28, 14, -1.0) }
        assertThrows(IllegalArgumentException::class.java) { TypicalRangePolicy.PersonalBaseline(28, 14, Double.NaN) }
    }

    @Test
    fun `metric keys are unique and round trip`() {
        assertThat(MetricId.entries.map { it.key }.toSet()).hasSize(MetricId.entries.size)
        MetricId.entries.forEach { assertThat(MetricId.fromKey(it.key)).isEqualTo(it) }
        assertThat(MetricId.fromKey("not_a_metric")).isNull()
    }

    @Test
    fun `labels contain no em dashes or exclamation marks`() {
        MetricCatalog.all.forEach {
            assertThat(it.label).doesNotContain("—")
            assertThat(it.label).doesNotContain("!")
        }
    }

    @Test
    fun `local date follows the record offset, not UTC`() {
        // 02:30 UTC is still the previous evening at UTC-5.
        assertThat(at("2030-03-10T02:30:00Z", -5).localDate).isEqualTo(LocalDate.of(2030, 3, 9))
        assertThat(at("2030-03-10T02:30:00Z", 0).localDate).isEqualTo(LocalDate.of(2030, 3, 10))
        assertThat(at("2030-03-09T23:30:00Z", 9).localDate).isEqualTo(LocalDate.of(2030, 3, 10))
    }

    @Test
    fun `measurement rejects reversed intervals and non finite values`() {
        assertThrows(IllegalArgumentException::class.java) {
            Measurement("a", MetricId.STEPS, at("2030-01-01T10:00:00Z"), at("2030-01-01T09:00:00Z"), 1.0, origin)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Measurement("b", MetricId.WEIGHT, at("2030-01-01T10:00:00Z"), at("2030-01-01T10:00:00Z"), Double.NaN, origin)
        }
    }

    @Test
    fun `daily series requires consecutive days`() {
        val d = LocalDate.of(2030, 1, 1)
        DailySeries(MetricId.STEPS, listOf(DailyValue.Missing(d), DailyValue.Present(d.plusDays(1), 1.0, sampleCount = 1)))
        assertThrows(IllegalArgumentException::class.java) {
            DailySeries(MetricId.STEPS, listOf(DailyValue.Missing(d), DailyValue.Missing(d.plusDays(2))))
        }
    }

    @Test
    fun `asleep duration sums sleeping stages and ignores awake`() {
        val session =
            SleepSession(
                sourceId = "s",
                start = at("2030-01-01T22:00:00Z"),
                end = at("2030-01-02T06:00:00Z"),
                stages =
                    listOf(
                        SleepStage(SleepStageType.LIGHT, at("2030-01-01T22:00:00Z"), at("2030-01-02T01:00:00Z")),
                        SleepStage(SleepStageType.AWAKE, at("2030-01-02T01:00:00Z"), at("2030-01-02T01:30:00Z")),
                        SleepStage(SleepStageType.DEEP, at("2030-01-02T01:30:00Z"), at("2030-01-02T03:00:00Z")),
                        SleepStage(SleepStageType.REM, at("2030-01-02T03:00:00Z"), at("2030-01-02T06:00:00Z"))
                    ),
                origin = origin
            )
        assertThat(session.duration).isEqualTo(Duration.ofHours(8))
        assertThat(session.asleepDuration).isEqualTo(Duration.ofMinutes(450))
    }

    @Test
    fun `sleep without stages counts the whole session`() {
        val session = SleepSession("s", at("2030-01-01T23:00:00Z"), at("2030-01-02T06:00:00Z"), emptyList(), origin)
        assertThat(session.asleepDuration).isEqualTo(Duration.ofHours(7))
    }

    @Test
    fun `baseline policy validates its window`() {
        assertThrows(IllegalArgumentException::class.java) { TypicalRangePolicy.PersonalBaseline(windowDays = 7, minimumDays = 8) }
        assertThrows(IllegalArgumentException::class.java) { TypicalRangePolicy.PersonalBaseline(windowDays = 0, minimumDays = 0) }
    }
}
