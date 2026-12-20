package dev.baker272.vitals.feature.settings.samsung

import android.app.Activity

/** Where Samsung Health (Tier 2) stands on this phone. */
enum class SamsungHealthStatus {
    /** Samsung Health is ready and the owner has allowed at least one kind of data. */
    CONNECTED,

    /** Samsung Health is ready and nothing is allowed yet. */
    NOT_CONNECTED,

    /** Samsung Health is not installed. */
    NOT_INSTALLED,

    /** Samsung Health needs an update before it can share data. */
    UPDATE_REQUIRED,

    /** Samsung Health cannot share data right now, or this build cannot reach it. */
    UNAVAILABLE
}

/**
 * What Settings needs from the Samsung Health Data SDK. Features never depend on a data source module, so `:app`
 * implements this and binds it, the same way it does for Health Connect onboarding.
 */
interface SamsungHealthGateway {
    /** True when this build also reads one year of past weight and body fat once, so the privacy screen must say so. */
    val bodyHistoryEnabled: Boolean

    /** Current status. Never shows any screen, so it is safe to call whenever Settings opens. */
    suspend fun status(): SamsungHealthStatus

    /** Shows Samsung Health's own consent screen, then returns the new status. Only call this from an explicit tap. */
    suspend fun requestAccess(activity: Activity): SamsungHealthStatus
}
