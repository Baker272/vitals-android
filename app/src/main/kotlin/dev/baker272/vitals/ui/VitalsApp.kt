package dev.baker272.vitals.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.baker272.vitals.R
import dev.baker272.vitals.core.designsystem.layout.VitalsNavItem
import dev.baker272.vitals.core.designsystem.layout.VitalsNavigationScaffold
import dev.baker272.vitals.core.designsystem.motion.rememberMotionEnabled
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.metric.MetricDetailScreen
import dev.baker272.vitals.feature.metric.MetricRoute
import dev.baker272.vitals.feature.onboarding.OnboardingGate
import dev.baker272.vitals.feature.onboarding.OnboardingUiState
import dev.baker272.vitals.feature.onboarding.OnboardingViewModel
import dev.baker272.vitals.feature.settings.diagnostics.DiagnosticsScreen
import dev.baker272.vitals.feature.settings.home.SettingsScreen
import dev.baker272.vitals.feature.settings.privacy.PrivacyRoute
import dev.baker272.vitals.feature.sleep.SleepScreen
import dev.baker272.vitals.feature.today.TodayScreen
import dev.baker272.vitals.feature.workouts.WorkoutsScreen
import dev.baker272.vitals.navigation.NavTransitions
import dev.baker272.vitals.navigation.Route
import dev.baker272.vitals.navigation.TopLevelDestination
import dev.baker272.vitals.navigation.opaqueComposable

/**
 * Navigation host and adaptive scaffold. Bottom bar on the cover display, rail when unfolded. The nav controller and
 * its back stack live above the scaffold, so fold, unfold and rotation keep the current destination.
 */
@Composable
fun VitalsApp(
    privacyRequest: Int,
    onFinish: () -> Unit,
    onDataDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppViewModel = hiltViewModel()
) {
    LifecycleResumeEffect(viewModel) {
        viewModel.onForeground()
        onPauseOrDispose { }
    }

    val onboardingViewModel: OnboardingViewModel = hiltViewModel()
    val onboarding by onboardingViewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    // Health Connect asked to see the privacy screen. The counter lets a second request re-open it after the owner left.
    // While true, Back on the privacy screen returns to Health Connect instead of the app's own screens.
    var openedFromHealthConnect by rememberSaveable { mutableStateOf(false) }
    // The privacy screen shown over the onboarding screens, from the welcome link or a Health Connect request.
    var gatePrivacy by rememberSaveable { mutableStateOf(false) }
    var handledRequest by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(privacyRequest, onboarding) {
        if (privacyRequest > handledRequest && onboarding != OnboardingUiState.Checking) {
            handledRequest = privacyRequest
            openedFromHealthConnect = true
            if (onboarding == OnboardingUiState.Done) {
                navController.navigate(Route.Privacy) { launchSingleTop = true }
            } else {
                gatePrivacy = true
            }
        }
    }
    val leaveGatePrivacy: () -> Unit = { if (openedFromHealthConnect) onFinish() else gatePrivacy = false }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destinations = TopLevelDestination.entries
    val selectedIndex = destinations.indexOfFirst { dest ->
        backStackEntry?.destination?.hasRoute(dest.route::class) == true
    }.coerceAtLeast(0)
    val items = destinations.map { VitalsNavItem(stringResource(it.labelRes), it.icon) }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (gatePrivacy && onboarding != OnboardingUiState.Done) {
            BackHandler(onBack = leaveGatePrivacy)
            PrivacyRoute(onBack = leaveGatePrivacy)
        } else {
            OnboardingGate(onOpenPrivacy = { gatePrivacy = true }, viewModel = onboardingViewModel) {
                VitalsNavigationScaffold(
                    items = items,
                    selectedIndex = selectedIndex,
                    onSelect = { index -> navController.navigateTopLevel(destinations[index].route) },
                    modifier = Modifier.safeDrawingPadding()
                ) {
                    VitalsNavHost(navController, openedFromHealthConnect, onFinish, onDataDeleted)
                }
            }
        }
    }
}

/** The app's screens. Back on the privacy screen leaves the app when Health Connect opened it. */
@Composable
private fun VitalsNavHost(
    navController: NavHostController,
    openedFromHealthConnect: Boolean,
    onFinish: () -> Unit,
    onDataDeleted: () -> Unit
) {
    val animated = rememberMotionEnabled()
    val transitions = remember(animated) { NavTransitions(animated) }
    NavHost(
        navController = navController,
        startDestination = Route.Today,
        enterTransition = { transitions.enter },
        exitTransition = { transitions.exit },
        popEnterTransition = { transitions.popEnter },
        popExitTransition = { transitions.popExit }
    ) {
        opaqueComposable<Route.Today> {
            TodayScreen(
                onOpenMetric = { navController.navigate(MetricRoute(it.key)) },
                onOpenSleep = { navController.navigateTopLevel(Route.Sleep) },
                onOpenWorkouts = { navController.navigateTopLevel(Route.Workouts) }
            )
        }
        opaqueComposable<MetricRoute> { MetricDetailScreen(onBack = { navController.popBackStack() }) }
        opaqueComposable<Route.Sleep> { SleepScreen() }
        opaqueComposable<Route.Workouts> { WorkoutsScreen() }
        opaqueComposable<Route.Insights> { PlaceholderScreen(R.string.nav_insights) }
        opaqueComposable<Route.Settings> {
            SettingsScreen(
                onOpenPrivacy = { navController.navigate(Route.Privacy) { launchSingleTop = true } },
                onOpenDiagnostics = { navController.navigate(Route.Diagnostics) { launchSingleTop = true } },
                onDataDeleted = onDataDeleted
            )
        }
        opaqueComposable<Route.Diagnostics> { DiagnosticsScreen(onBack = { navController.popBackStack() }) }
        opaqueComposable<Route.Privacy> {
            val leave: () -> Unit = { if (openedFromHealthConnect) onFinish() else navController.popBackStack() }
            BackHandler(enabled = openedFromHealthConnect, onBack = leave)
            PrivacyRoute(onBack = leave)
        }
    }
}

/** Switches to a top-level tab the way the navigation bar does, keeping each tab's saved state. */
private fun NavHostController.navigateTopLevel(route: Route) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Stand-in until each feature module provides its screen. */
@Composable
private fun PlaceholderScreen(@StringRes titleRes: Int, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.placeholder_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Cover display", widthDp = 360, heightDp = 780)
@Preview(name = "Main display", widthDp = 840, heightDp = 760)
@Composable
private fun PlaceholderScreenPreview() {
    VitalsTheme {
        PlaceholderScreen(R.string.nav_today)
    }
}
