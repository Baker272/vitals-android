package dev.baker272.vitals.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.baker272.vitals.core.common.ThemeMode
import dev.baker272.vitals.core.common.ThemePalette
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [AppearanceStore] backed by the shared settings DataStore. An unknown stored value reads as the default. */
class DataStoreAppearanceStore @Inject constructor(private val dataStore: DataStore<Preferences>) : AppearanceStore {
    override val themeMode: Flow<ThemeMode> =
        dataStore.data.map { prefs -> ThemeMode.entries.firstOrNull { it.name == prefs[THEME_MODE] } ?: ThemeMode.SYSTEM }

    override val themePalette: Flow<ThemePalette> =
        dataStore.data.map { prefs -> ThemePalette.entries.firstOrNull { it.name == prefs[THEME_PALETTE] } ?: ThemePalette.CALM_PAPER }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    override suspend fun setThemePalette(palette: ThemePalette) {
        dataStore.edit { it[THEME_PALETTE] = palette.name }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
    }
}
