package dev.baker272.vitals.core.common

import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.RecordingMethod

/**
 * Says where a number came from. Samsung Health records carry no device type, so the text names the app and never says
 * "your watch" (see the 2026-12-19 origin wording decision).
 */
object OriginText {
    /** Package name of Samsung Health. */
    const val SAMSUNG_HEALTH_PACKAGE = "com.sec.android.app.shealth"

    private const val OTHER_APP = "another app"
    private const val SAMSUNG_HEALTH = "Samsung Health"

    /** The writing app's display name. Packages the app does not know are shown as "another app". */
    fun app(origin: DataOrigin): String = if (origin.packageName == SAMSUNG_HEALTH_PACKAGE) SAMSUNG_HEALTH else OTHER_APP

    /** For example "Samsung Health, recorded automatically". */
    fun describe(origin: DataOrigin): String {
        val how = when (origin.recordingMethod) {
            RecordingMethod.ACTIVELY_RECORDED -> "recorded during a session"
            RecordingMethod.AUTOMATICALLY_RECORDED -> "recorded automatically"
            RecordingMethod.MANUAL_ENTRY -> "entered by hand"
            RecordingMethod.UNKNOWN -> null
        }
        return listOfNotNull(app(origin), how).joinToString(", ")
    }

    /** One line for several origins, without repeats. Empty input gives null. */
    fun describeAll(origins: Collection<DataOrigin>): String? =
        origins.map(::describe).distinct().takeIf { it.isNotEmpty() }?.joinToString("; ")
}
