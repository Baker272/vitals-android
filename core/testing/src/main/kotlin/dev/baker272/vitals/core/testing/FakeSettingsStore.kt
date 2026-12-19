package dev.baker272.vitals.core.testing

import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.datastore.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [SettingsStore] for feature tests. Starts at the defaults: US units, app lock off. */
class FakeSettingsStore(unitSystem: UnitSystem = UnitSystem.US, appLockEnabled: Boolean = false) : SettingsStore {
    private val units = MutableStateFlow(unitSystem)
    private val lock = MutableStateFlow(appLockEnabled)

    override val unitSystem: Flow<UnitSystem> = units
    override val appLockEnabled: Flow<Boolean> = lock

    override suspend fun setUnitSystem(unitSystem: UnitSystem) {
        units.value = unitSystem
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        lock.value = enabled
    }

    override suspend fun clear() {
        units.value = UnitSystem.US
        lock.value = false
    }
}
