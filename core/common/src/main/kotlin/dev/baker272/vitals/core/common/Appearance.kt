package dev.baker272.vitals.core.common

/** Whether the app follows the system light or dark setting, or is fixed to one. */
enum class ThemeMode {
    /** Follow the system. The default. */
    SYSTEM,

    /** Always light. */
    LIGHT,

    /** Always dark. */
    DARK
}

/** The color palette. Every palette has a light and a dark scheme, and none uses red for health values. */
enum class ThemePalette {
    /** Warm paper with a sage accent. The default (decision D9). */
    CALM_PAPER,

    /** Cool slate with an indigo accent. */
    DUSK,

    /** Warm sand with a teal accent. */
    SUNRISE,

    /** Colors taken from the phone wallpaper by Android. */
    MATERIAL_YOU
}
