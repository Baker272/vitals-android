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

    /**
     * Package prefix of Health Connect's own on-phone step counter. Whatever follows the prefix is a per-device suffix and
     * is treated as opaque.
     */
    const val PHONE_PACKAGE_PREFIX = "com.android.healthconnect.phone"

    private const val THIS_PHONE = "this phone"
    private const val OTHER_APP = "another app"
    private const val SAMSUNG_HEALTH = "Samsung Health"

    /**
     * The writer's display name. Samsung Health and the phone's own step counter are named, and packages the app does not
     * know are shown as "another app".
     */
    fun app(origin: DataOrigin): String = when {
        origin.packageName == SAMSUNG_HEALTH_PACKAGE -> SAMSUNG_HEALTH
        origin.packageName.startsWith("$PHONE_PACKAGE_PREFIX.") || origin.packageName == PHONE_PACKAGE_PREFIX -> THIS_PHONE
        else -> OTHER_APP
    }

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
