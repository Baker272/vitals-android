package dev.baker272.vitals.core.testing

import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.datastore.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [SettingsStore] for feature tests. Starts at the defaults: US units, app lock off, no max heart rate. */
class FakeSettingsStore(unitSystem: UnitSystem = UnitSystem.US, appLockEnabled: Boolean = false, maxHeartRate: Double? = null) :
    SettingsStore {
    private val units = MutableStateFlow(unitSystem)
    private val lock = MutableStateFlow(appLockEnabled)
    private val maxHr = MutableStateFlow(maxHeartRate)

    override val unitSystem: Flow<UnitSystem> = units
    override val appLockEnabled: Flow<Boolean> = lock
    override val maxHeartRate: Flow<Double?> = maxHr

    override suspend fun setUnitSystem(unitSystem: UnitSystem) {
        units.value = unitSystem
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        lock.value = enabled
    }

    override suspend fun setMaxHeartRate(bpm: Double?) {
        maxHr.value = bpm
    }

    override suspend fun clear() {
        units.value = UnitSystem.US
        lock.value = false
        maxHr.value = null
    }
}
