package dev.baker272.vitals.navigation

import kotlinx.serialization.Serializable

/** Type-safe top-level routes. */
sealed interface Route {
    @Serializable
    data object Today : Route

    @Serializable
    data object Sleep : Route

    @Serializable
    data object Workouts : Route

    @Serializable
    data object Insights : Route

    @Serializable
    data object Settings : Route

    /** Privacy screen. Not a top-level destination; Health Connect and Settings open it. */
    @Serializable
    data object Privacy : Route

    /** Data check. Not a top-level destination; Settings opens it. */
    @Serializable
    data object Diagnostics : Route
}
