package dev.baker272.vitals.core.datastore

import dev.baker272.vitals.core.common.UnitSystem
import kotlinx.coroutines.flow.Flow

/** The owner's app settings. Stored on the phone only. Defaults: US units, app lock off (decision D8). */
interface SettingsStore {
    /** Which units the UI shows. [UnitSystem.US] until the owner changes it. */
    val unitSystem: Flow<UnitSystem>

    /** Whether the system biometric prompt guards the app. False until the owner turns it on. */
    val appLockEnabled: Flow<Boolean>

    suspend fun setUnitSystem(unitSystem: UnitSystem)

    suspend fun setAppLockEnabled(enabled: Boolean)

    /** Removes every saved setting and the welcome flag, so the app starts like a fresh install. */
    suspend fun clear()
}
