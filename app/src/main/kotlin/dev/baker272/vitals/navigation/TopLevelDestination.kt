package dev.baker272.vitals.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.baker272.vitals.R
import dev.baker272.vitals.core.designsystem.icon.VitalsIcons

/** The five top-level destinations, in navigation order. */
enum class TopLevelDestination(val route: Route, @StringRes val labelRes: Int, val icon: ImageVector) {
    Today(Route.Today, R.string.nav_today, VitalsIcons.Today),
    Sleep(Route.Sleep, R.string.nav_sleep, VitalsIcons.Sleep),
    Workouts(Route.Workouts, R.string.nav_workouts, VitalsIcons.Workouts),
    Insights(Route.Insights, R.string.nav_insights, VitalsIcons.Insights),
    Settings(Route.Settings, R.string.nav_settings, VitalsIcons.Settings)
}
