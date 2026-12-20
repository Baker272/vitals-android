package dev.baker272.vitals.core.common

import dev.baker272.vitals.core.model.MetricUnit
import java.text.NumberFormat
import java.time.Duration
import java.util.Locale
import kotlin.math.roundToLong

/**
 * A value ready to show: the [number] in large type and the [unit] beside it in small type.
 * [spoken] is the same value as one phrase for TalkBack, with unit words written out.
 */
data class DisplayValue(val number: String, val unit: String, val spoken: String) {
    /** Number and unit on one line, for charts and captions. */
    val text: String get() = if (unit.isEmpty()) number else "$number $unit"
}

/** Converts internal metric units to display text in the chosen [UnitSystem]. */
class ValueText(private val units: UnitSystem = UnitSystem.US, private val locale: Locale = Locale.US) {
    private fun grouped(value: Double, fractionDigits: Int): String = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = fractionDigits
        maximumFractionDigits = fractionDigits
    }.format(value)

    /** Formats [value], which is in the internal unit [unit]. */
    fun format(unit: MetricUnit, value: Double): DisplayValue = when (unit) {
        MetricUnit.COUNT -> plain(grouped(value, 0), "")
        MetricUnit.METERS -> distance(value)
        MetricUnit.KILOCALORIES -> plain(grouped(value, 0), "kcal", "kilocalories")
        MetricUnit.BEATS_PER_MINUTE -> plain(grouped(value, 0), "bpm", "beats per minute")
        MetricUnit.MILLISECONDS -> plain(grouped(value, 0), "ms", "milliseconds")
        MetricUnit.PERCENT -> plain(grouped(value, 0), "%", "percent")
        MetricUnit.BREATHS_PER_MINUTE -> plain(grouped(value, 1), "breaths/min", "breaths per minute")
        MetricUnit.DEGREES_CELSIUS_DELTA -> temperatureChange(value)
        MetricUnit.SECONDS -> duration(value)
        MetricUnit.KILOGRAMS -> weight(value)
        MetricUnit.ML_PER_KG_PER_MINUTE -> plain(grouped(value, 1), "mL/kg/min", "milliliters per kilogram per minute")
        MetricUnit.MILLIMETERS_OF_MERCURY -> plain(grouped(value, 0), "mmHg", "millimeters of mercury")
    }

    /** Walking or running pace for [metersPerSecond], for example "14:10 /mi" or "8:49 /km". */
    fun pace(metersPerSecond: Double): DisplayValue {
        val perUnit = if (units == UnitSystem.US) METERS_PER_MILE else METERS_PER_KILOMETER
        val seconds = (perUnit / metersPerSecond).roundToLong()
        val minutes = seconds / SECONDS_PER_MINUTE
        val number = "$minutes:${(seconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')}"
        val unit = if (units == UnitSystem.US) "/mi" else "/km"
        val spoken = if (units == UnitSystem.US) "per mile" else "per kilometer"
        return DisplayValue(number, unit, "$number minutes $spoken")
    }

    /** Cycling speed for [metersPerSecond], for example "12.4 mph" or "20.0 km/h". */
    fun speed(metersPerSecond: Double): DisplayValue = when (units) {
        UnitSystem.US -> plain(grouped(metersPerSecond * SECONDS_PER_HOUR / METERS_PER_MILE, 1), "mph", "miles per hour")
        UnitSystem.METRIC -> plain(grouped(metersPerSecond * SECONDS_PER_HOUR / METERS_PER_KILOMETER, 1), "km/h", "kilometers per hour")
    }

    /** A range such as "7,000 to 11,000" or "6 h 40 min to 8 h 5 min", with the unit once at the end. */
    fun range(unit: MetricUnit, low: Double, high: Double): String {
        val lower = format(unit, low)
        val upper = format(unit, high)
        return if (upper.unit.isEmpty()) "${lower.number} to ${upper.number}" else "${lower.number} to ${upper.text}"
    }

    private fun plain(number: String, unit: String, spokenUnit: String = unit): DisplayValue =
        DisplayValue(number, unit, if (spokenUnit.isEmpty()) number else "$number $spokenUnit")

    private fun distance(meters: Double): DisplayValue = when (units) {
        UnitSystem.US -> plain(grouped(meters / METERS_PER_MILE, 2), "mi", "miles")
        UnitSystem.METRIC -> plain(grouped(meters / METERS_PER_KILOMETER, 2), "km", "kilometers")
    }

    private fun weight(kilograms: Double): DisplayValue = when (units) {
        UnitSystem.US -> plain(grouped(kilograms * POUNDS_PER_KILOGRAM, 1), "lb", "pounds")
        UnitSystem.METRIC -> plain(grouped(kilograms, 1), "kg", "kilograms")
    }

    private fun temperatureChange(celsiusDelta: Double): DisplayValue {
        val shown = if (units == UnitSystem.US) celsiusDelta * FAHRENHEIT_PER_CELSIUS else celsiusDelta
        val sign = if (shown > 0.0) "+" else ""
        val symbol = if (units == UnitSystem.US) "°F" else "°C"
        val spoken = if (units == UnitSystem.US) "degrees Fahrenheit" else "degrees Celsius"
        return plain(sign + grouped(shown, 1), symbol, spoken)
    }

    /** A duration given in seconds. The whole value is the number and the unit is empty, as in "7 h 42 min". */
    private fun duration(seconds: Double): DisplayValue {
        val text = TimeText.duration(Duration.ofSeconds(seconds.roundToLong()))
        return DisplayValue(text, "", text.replace(" h", " hours").replace(" min", " minutes"))
    }

    private companion object {
        const val METERS_PER_MILE = 1609.344
        const val METERS_PER_KILOMETER = 1000.0
        const val POUNDS_PER_KILOGRAM = 2.2046226218
        const val FAHRENHEIT_PER_CELSIUS = 1.8
        const val SECONDS_PER_MINUTE = 60
        const val SECONDS_PER_HOUR = 3600.0
    }
}
