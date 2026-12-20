package dev.baker272.vitals.core.datastore

import dev.baker272.vitals.core.common.ThemeMode
import dev.baker272.vitals.core.common.ThemePalette
import kotlinx.coroutines.flow.Flow

/** How the app looks: light or dark, and which palette. Stored on the phone only. */
interface AppearanceStore {
    /** [ThemeMode.SYSTEM] until the owner changes it. */
    val themeMode: Flow<ThemeMode>

    /** [ThemePalette.CALM_PAPER] until the owner changes it. */
    val themePalette: Flow<ThemePalette>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setThemePalette(palette: ThemePalette)
}
