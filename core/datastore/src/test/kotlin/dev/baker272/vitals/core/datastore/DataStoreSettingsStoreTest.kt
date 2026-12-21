package dev.baker272.vitals.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreSettingsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.newDataStore() = PreferenceDataStoreFactory.create(scope = backgroundScope) {
        File(folder.root, "settings.preferences_pb")
    }

    @Test
    fun defaultsAreUsUnitsAndLockOff() = runTest(UnconfinedTestDispatcher()) {
        val store = DataStoreSettingsStore(newDataStore())

        assertThat(store.unitSystem.first()).isEqualTo(UnitSystem.US)
        assertThat(store.appLockEnabled.first()).isFalse()
    }

    @Test
    fun savesEachSettingIndependently() = runTest(UnconfinedTestDispatcher()) {
        val store = DataStoreSettingsStore(newDataStore())

        store.setUnitSystem(UnitSystem.METRIC)
        store.setAppLockEnabled(true)

        assertThat(store.unitSystem.first()).isEqualTo(UnitSystem.METRIC)
        assertThat(store.appLockEnabled.first()).isTrue()
    }

    @Test
    fun unknownStoredUnitFallsBackToUs() = runTest(UnconfinedTestDispatcher()) {
        val dataStore = newDataStore()
        dataStore.edit { it[stringPreferencesKey("unit_system")] = "FURLONGS" }

        assertThat(DataStoreSettingsStore(dataStore).unitSystem.first()).isEqualTo(UnitSystem.US)
    }

    @Test
    fun clearAlsoRemovesTheWelcomeFlag() = runTest(UnconfinedTestDispatcher()) {
        val dataStore = newDataStore()
        val settings = DataStoreSettingsStore(dataStore)
        val onboarding = DataStoreOnboardingStore(dataStore)
        settings.setUnitSystem(UnitSystem.METRIC)
        settings.setAppLockEnabled(true)
        onboarding.markOnboardingDone()

        settings.clear()

        assertThat(settings.unitSystem.first()).isEqualTo(UnitSystem.US)
        assertThat(settings.appLockEnabled.first()).isFalse()
        assertThat(onboarding.onboardingDone.first()).isFalse()
    }

    @Test
    fun maxHeartRateIsUnsetUntilSavedAndNullRemovesIt() = runTest(UnconfinedTestDispatcher()) {
        val store = DataStoreSettingsStore(newDataStore())
        assertThat(store.maxHeartRate.first()).isNull()

        store.setMaxHeartRate(185.0)
        assertThat(store.maxHeartRate.first()).isEqualTo(185.0)

        store.setMaxHeartRate(null)
        assertThat(store.maxHeartRate.first()).isNull()
    }

    @Test
    fun clearRemovesMaxHeartRate() = runTest(UnconfinedTestDispatcher()) {
        val store = DataStoreSettingsStore(newDataStore())
        store.setMaxHeartRate(185.0)

        store.clear()

        assertThat(store.maxHeartRate.first()).isNull()
    }
}
