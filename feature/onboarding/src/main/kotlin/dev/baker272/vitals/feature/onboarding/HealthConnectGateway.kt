package dev.baker272.vitals.feature.onboarding

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

/** Whether Health Connect can be used on this phone. */
enum class HealthConnectStatus { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

/**
 * What onboarding needs from Health Connect. Features never depend on the data source module, so `:app` implements this
 * with the Health Connect SDK and binds it.
 */
interface HealthConnectGateway {
    /** Current SDK status. Checked on every launch and every resume. */
    fun status(): HealthConnectStatus

    /** The read permissions v0.1 asks for, one per record type. */
    val readPermissions: Set<String>

    /** The Health Connect permission screen. Its result is the set of permissions the owner granted. */
    val permissionContract: ActivityResultContract<Set<String>, Set<String>>

    /** Ways to open the place where Health Connect can be updated, most preferred first. The first that some app can handle is used. */
    fun updateIntents(): List<Intent>
}
