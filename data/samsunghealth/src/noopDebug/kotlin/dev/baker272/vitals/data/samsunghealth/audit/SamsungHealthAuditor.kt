package dev.baker272.vitals.data.samsunghealth.audit

import android.app.Activity
import android.content.Context
import java.time.Instant

/**
 * Debug audit stand-in for builds without the Samsung Health Data SDK, such as public CI. Never reaches Samsung Health.
 * The SDK-backed version lives in src/sdkDebug and has the same shape.
 */
@Suppress("UnusedPrivateProperty")
class SamsungHealthAuditor(private val context: Context, private val windowDays: Int = DEFAULT_WINDOW_DAYS) {
    /** Always false: this build has no SDK. */
    val inBuild: Boolean = false

    /** Short availability label for the screen and the report. */
    @Suppress("RedundantSuspendModifier")
    suspend fun availability(): String = NOT_BUILT

    /** Never called while [inBuild] is false. */
    @Suppress("RedundantSuspendModifier", "UnusedParameter")
    suspend fun requestReadAccess(activity: Activity): Int = error("Tier 2 is not in this build")

    /** Returns an empty result. */
    @Suppress("RedundantSuspendModifier")
    suspend fun run(): SamsungAuditResult = SamsungAuditResult(NOT_BUILT, windowDays, Instant.now(), emptyList())

    companion object {
        /** Same window as the Health Connect audit. */
        const val DEFAULT_WINDOW_DAYS = 30
        private const val NOT_BUILT = "not in this build"
    }
}
