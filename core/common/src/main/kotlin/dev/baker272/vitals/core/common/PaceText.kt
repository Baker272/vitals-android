package dev.baker272.vitals.core.common

import java.text.NumberFormat
import kotlin.math.roundToLong

private const val METERS_PER_MILE = 1609.344
private const val METERS_PER_KILOMETER = 1000.0
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600.0

/** Walking or running pace for [metersPerSecond], for example "14:10 /mi" or "8:49 /km". */
fun ValueText.pace(metersPerSecond: Double): DisplayValue {
    val perUnit = if (units == UnitSystem.US) METERS_PER_MILE else METERS_PER_KILOMETER
    val seconds = (perUnit / metersPerSecond).roundToLong()
    val number = "${seconds / SECONDS_PER_MINUTE}:${(seconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')}"
    val unit = if (units == UnitSystem.US) "/mi" else "/km"
    val spoken = if (units == UnitSystem.US) "per mile" else "per kilometer"
    return DisplayValue(number, unit, "$number minutes $spoken")
}

/** Cycling speed for [metersPerSecond], for example "12.4 mph" or "20.0 km/h". */
fun ValueText.speed(metersPerSecond: Double): DisplayValue {
    val us = units == UnitSystem.US
    val perHour = metersPerSecond * SECONDS_PER_HOUR / if (us) METERS_PER_MILE else METERS_PER_KILOMETER
    val number = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(perHour)
    val unit = if (us) "mph" else "km/h"
    return DisplayValue(number, unit, "$number ${if (us) "miles per hour" else "kilometers per hour"}")
}
