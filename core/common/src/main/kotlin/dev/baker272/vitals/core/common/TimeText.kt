package dev.baker272.vitals.core.common

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Human-readable time text. Raw ISO strings and bare minute counts never reach the screen. */
object TimeText {
    private const val MINUTES_PER_HOUR = 60L
    private const val HOURS_PER_DAY = 24L

    /** A duration as "7 h 42 min", "42 min" or "8 h". Rounds to the nearest minute. */
    fun duration(duration: Duration): String {
        val totalMinutes = (duration.seconds + SECONDS_ROUNDING) / SECONDS_PER_MINUTE
        val hours = totalMinutes / MINUTES_PER_HOUR
        val minutes = totalMinutes % MINUTES_PER_HOUR
        return when {
            totalMinutes <= 0L -> "0 min"
            hours == 0L -> "$minutes min"
            minutes == 0L -> "$hours h"
            else -> "$hours h $minutes min"
        }
    }

    /** A day as "Tue 8 Dec". */
    fun day(date: LocalDate, locale: Locale = Locale.getDefault()): String = DateTimeFormatter.ofPattern("EEE d MMM", locale).format(date)

    /** A time of day as "6:52 am". */
    fun timeOfDay(instant: Instant, zone: ZoneId, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern("h:mm a", locale).format(instant.atZone(zone)).lowercase(locale)

    /**
     * When data was last refreshed as a phrase that follows "Updated": "just now", "5 min ago", "3 h ago" or "Tue 8 Dec".
     * Null when no sync has completed yet.
     */
    fun sinceUpdate(lastSuccess: Instant?, now: Instant, zone: ZoneId, locale: Locale = Locale.getDefault()): String? {
        if (lastSuccess == null) return null
        val age = Duration.between(lastSuccess, now)
        return when {
            age.toMinutes() < 1 -> "just now"
            age.toMinutes() < MINUTES_PER_HOUR -> "${age.toMinutes()} min ago"
            age.toHours() < HOURS_PER_DAY -> "${age.toHours()} h ago"
            else -> day(lastSuccess.atZone(zone).toLocalDate(), locale)
        }
    }

    /** The full header line: "Updated 5 min ago", or "Not updated yet" when no sync has completed. */
    fun lastUpdated(lastSuccess: Instant?, now: Instant, zone: ZoneId, locale: Locale = Locale.getDefault()): String =
        sinceUpdate(lastSuccess, now, zone, locale)?.let { "Updated $it" } ?: "Not updated yet"

    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_ROUNDING = 30L
}
