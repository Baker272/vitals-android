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
}
