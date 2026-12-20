package dev.baker272.vitals.core.datastore

import dev.baker272.vitals.core.common.UnitSystem
import kotlinx.coroutines.flow.Flow

/** The owner's app settings. Stored on the phone only. Defaults: US units, app lock off (decision D8). */
interface SettingsStore {
    /** Which units the UI shows. [UnitSystem.US] until the owner changes it. */
    val unitSystem: Flow<UnitSystem>

    /** Whether the system biometric prompt guards the app. False until the owner turns it on. */
    val appLockEnabled: Flow<Boolean>

    /**
     * The owner's maximum heart rate in bpm, used for heart rate zones. Null until the owner sets it. Never guessed from age
     * (W8): it is only ever typed in, or confirmed from the owner's own workouts.
     */
    val maxHeartRate: Flow<Double?>

    suspend fun setUnitSystem(unitSystem: UnitSystem)

    suspend fun setAppLockEnabled(enabled: Boolean)

    /** Saves [bpm], or removes the setting when it is null. */
    suspend fun setMaxHeartRate(bpm: Double?)

    /** Removes every saved setting and the welcome flag, so the app starts like a fresh install. */
    suspend fun clear()
}
