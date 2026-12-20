package dev.baker272.vitals.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

/**
 * Adds a destination drawn on an opaque background. During a transition the entering and leaving screens are both on
 * screen, so a destination with no background lets the other one show through and the two overlap. Every destination goes
 * through this, so no screen has to remember to paint its own background.
 */
inline fun <reified T : Any> NavGraphBuilder.opaqueComposable(crossinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry ->
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content(entry) }
    }
}
