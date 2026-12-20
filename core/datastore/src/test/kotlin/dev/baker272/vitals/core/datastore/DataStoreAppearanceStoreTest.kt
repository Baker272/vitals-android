package dev.baker272.vitals.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.ThemeMode
import dev.baker272.vitals.core.common.ThemePalette
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreAppearanceStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.newDataStore() = PreferenceDataStoreFactory.create(scope = backgroundScope) {
        File(folder.root, "settings.preferences_pb")
    }

    @Test
    fun defaultsAreSystemAndCalmPaper() = runTest(UnconfinedTestDispatcher()) {
        val store = DataStoreAppearanceStore(newDataStore())

        assertThat(store.themeMode.first()).isEqualTo(ThemeMode.SYSTEM)
        assertThat(store.themePalette.first()).isEqualTo(ThemePalette.CALM_PAPER)
    }

    @Test
    fun savesModeAndPaletteIndependently() = runTest(UnconfinedTestDispatcher()) {
        val store = DataStoreAppearanceStore(newDataStore())

        store.setThemeMode(ThemeMode.DARK)
        store.setThemePalette(ThemePalette.DUSK)

        assertThat(store.themeMode.first()).isEqualTo(ThemeMode.DARK)
        assertThat(store.themePalette.first()).isEqualTo(ThemePalette.DUSK)
    }

    @Test
    fun unknownStoredValuesFallBackToDefaults() = runTest(UnconfinedTestDispatcher()) {
        val dataStore = newDataStore()
        dataStore.edit {
            it[stringPreferencesKey("theme_mode")] = "SEPIA"
            it[stringPreferencesKey("theme_palette")] = "NEON"
        }
        val store = DataStoreAppearanceStore(dataStore)

        assertThat(store.themeMode.first()).isEqualTo(ThemeMode.SYSTEM)
        assertThat(store.themePalette.first()).isEqualTo(ThemePalette.CALM_PAPER)
    }
}
