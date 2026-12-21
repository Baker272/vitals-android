package dev.baker272.vitals.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.baker272.vitals.core.common.UnitSystem
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [SettingsStore] backed by the shared settings Preferences DataStore. An unknown stored value reads as the default. */
class DataStoreSettingsStore @Inject constructor(private val dataStore: DataStore<Preferences>) : SettingsStore {
    override val unitSystem: Flow<UnitSystem> =
        dataStore.data.map { prefs -> UnitSystem.entries.firstOrNull { it.name == prefs[UNIT_SYSTEM] } ?: UnitSystem.US }

    override val appLockEnabled: Flow<Boolean> = dataStore.data.map { it[APP_LOCK] ?: false }

    override val maxHeartRate: Flow<Double?> = dataStore.data.map { prefs -> prefs[MAX_HEART_RATE]?.takeIf { it > 0 } }

    override suspend fun setUnitSystem(unitSystem: UnitSystem) {
        dataStore.edit { it[UNIT_SYSTEM] = unitSystem.name }
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[APP_LOCK] = enabled }
    }

    override suspend fun setMaxHeartRate(bpm: Double?) {
        dataStore.edit { if (bpm == null) it.remove(MAX_HEART_RATE) else it[MAX_HEART_RATE] = bpm }
    }

    override suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private companion object {
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val MAX_HEART_RATE = doublePreferencesKey("max_heart_rate")
    }
}
