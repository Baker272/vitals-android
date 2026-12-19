package dev.baker272.vitals.core.common

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.jupiter.api.Test

class TimeTextTest {
    private val zone = ZoneOffset.UTC
    private val now = Instant.parse("2030-01-31T12:00:00Z")

    @Test
    fun `durations read as hours and minutes`() {
        assertThat(TimeText.duration(Duration.ofMinutes(462))).isEqualTo("7 h 42 min")
        assertThat(TimeText.duration(Duration.ofMinutes(42))).isEqualTo("42 min")
        assertThat(TimeText.duration(Duration.ofHours(8))).isEqualTo("8 h")
        assertThat(TimeText.duration(Duration.ZERO)).isEqualTo("0 min")
    }

    @Test
    fun `durations round to the nearest minute`() {
        assertThat(TimeText.duration(Duration.ofSeconds(29))).isEqualTo("0 min")
        assertThat(TimeText.duration(Duration.ofSeconds(30))).isEqualTo("1 min")
        assertThat(TimeText.duration(Duration.ofSeconds(59 * 60 + 40))).isEqualTo("1 h")
    }

    @Test
    fun `days read as weekday, date and month`() {
        assertThat(TimeText.day(LocalDate.of(2030, 12, 3), Locale.US)).isEqualTo("Tue 3 Dec")
    }

    @Test
    fun `time of day is lowercase am and pm`() {
        assertThat(TimeText.timeOfDay(Instant.parse("2030-01-31T06:52:00Z"), zone, Locale.US)).isEqualTo("6:52 am")
        assertThat(TimeText.timeOfDay(Instant.parse("2030-01-31T23:05:00Z"), zone, Locale.US)).isEqualTo("11:05 pm")
    }

    @Test
    fun `last updated steps through minutes, hours and dates`() {
        fun text(ago: Duration?) = TimeText.lastUpdated(ago?.let { now - it }, now, zone, Locale.US)
        assertThat(text(null)).isEqualTo("Not updated yet")
        assertThat(text(Duration.ofSeconds(20))).isEqualTo("Updated just now")
        assertThat(text(Duration.ofMinutes(5))).isEqualTo("Updated 5 min ago")
        assertThat(text(Duration.ofHours(3))).isEqualTo("Updated 3 h ago")
        assertThat(text(Duration.ofHours(48))).isEqualTo("Updated Tue 29 Jan")
    }

    @Test
    fun `since update is the phrase after the word Updated`() {
        assertThat(TimeText.sinceUpdate(null, now, zone, Locale.US)).isNull()
        assertThat(TimeText.sinceUpdate(now - Duration.ofMinutes(5), now, zone, Locale.US)).isEqualTo("5 min ago")
        assertThat(TimeText.sinceUpdate(now - Duration.ofSeconds(5), now, zone, Locale.US)).isEqualTo("just now")
    }

    private operator fun Instant.minus(duration: Duration): Instant = minus(duration as java.time.temporal.TemporalAmount)
}
