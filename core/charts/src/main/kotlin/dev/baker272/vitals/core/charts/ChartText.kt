package dev.baker272.vitals.core.charts

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Human-readable text for charts: the TalkBack summary and the scrub label. Pure Kotlin, so it is unit tested. */
object ChartText {
    /** Shown where a label has nothing to say. Never blank, because a blank label can make Vico throw. */
    internal const val NO_DATA_MARK = "-"
    private const val MOSTLY_SHARE = 0.75
    private const val HALF = 0.5

    /**
     * One sentence that describes a chart to TalkBack, for example
     * "Steps, last 7 days, from 4,210 to 11,830, mostly within your usual range."
     *
     * Describes only; it never judges a value. [formatValue] turns an internal-unit value into display text.
     */
    fun summary(label: String, data: ChartData, formatValue: (Double) -> String, locale: Locale = Locale.getDefault()): String {
        val span = "last ${data.points.size} ${if (data.points.size == 1) "day" else "days"}"
        val present = data.presentValues
        if (present.isEmpty()) return "$label, $span, no data."
        val low = present.min()
        val high = present.max()
        val parts = mutableListOf(label, span)
        parts += if (low == high) "steady at ${formatValue(low)}" else "from ${formatValue(low)} to ${formatValue(high)}"
        if (low != high) parts += latestPhrase(data, formatValue, locale)
        data.usualRange?.let { parts += rangePhrase(present, it) }
        val missing = data.points.size - present.size
        if (missing > 0) parts += "$missing ${if (missing == 1) "day" else "days"} with no data"
        return parts.joinToString(", ") + "."
    }

    private fun latestPhrase(data: ChartData, formatValue: (Double) -> String, locale: Locale): String {
        val lastPresent = data.points.last { it.value != null }
        val value = formatValue(checkNotNull(lastPresent.value))
        return if (lastPresent === data.points.last()) "latest $value" else "latest $value on ${day(lastPresent.date, locale)}"
    }

    private fun rangePhrase(present: List<Double>, range: UsualRange): String {
        val total = present.size.toDouble()
        val inside = present.count { it in range } / total
        val above = present.count { it > range.high } / total
        val below = present.count { it < range.low } / total
        return when {
            inside >= MOSTLY_SHARE -> "mostly within your usual range"
            above > HALF -> "mostly above your usual range"
            below > HALF -> "mostly below your usual range"
            else -> "sometimes above and sometimes below your usual range"
        }
    }

    /**
     * The day at x position [x] of a chart whose first day is [startEpochDay], as "Tue 8 Dec". Never blank: a blank axis
     * label makes Vico throw. A null start (a model with no start day) reads as a dash.
     */
    fun dayAt(startEpochDay: Long?, x: Double, locale: Locale = Locale.getDefault()): String =
        if (startEpochDay == null) NO_DATA_MARK else day(LocalDate.ofEpochDay(startEpochDay + x.toLong()), locale)

    /** A day as "Tue 8 Dec". */
    fun day(date: LocalDate, locale: Locale = Locale.getDefault()): String = DateTimeFormatter.ofPattern("EEE d MMM", locale).format(date)

    /** The label shown while scrubbing: the day and its value, or "No data" for a gap. */
    fun scrub(point: ChartPoint, formatValue: (Double) -> String, locale: Locale = Locale.getDefault()): String =
        "${day(point.date, locale)}: ${point.value?.let(formatValue) ?: "No data"}"

    /** What TalkBack says for the selected day: "Tue 8 Dec, 7 h 42 min", or "Tue 8 Dec, no data" for a gap. */
    fun spoken(point: ChartPoint, formatValue: (Double) -> String, locale: Locale = Locale.getDefault()): String =
        "${day(point.date, locale)}, ${point.value?.let(formatValue) ?: "no data"}"
}
