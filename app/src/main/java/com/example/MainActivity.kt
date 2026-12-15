package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.GameTurboViewModel
import com.example.ui.screens.ArenaScreen
import com.example.ui.screens.SpaceScreen
import com.example.ui.screens.TelemetryScreen
import com.example.ui.screens.TuningScreen
import com.example.ui.theme.GameTurboTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import kotlinx.serialization.Serializable

@Serializable
sealed interface TurboRoute {
    @Serializable
    data object Space : TurboRoute

    @Serializable
    data object Telemetry : TurboRoute

    @Serializable
    data object Tuning : TurboRoute

    @Serializable
    data object Arena : TurboRoute
}

private data class NavDestinationItem(
    val route: TurboRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianSurface.toArgb())
        )
        setContent {
            GameTurboTheme {
                GameTurboApp(
                    onApplyWindowSettings = { keepAwake, useBrightnessOverride, brightness ->
                        if (keepAwake) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                        val lp = window.attributes
                        lp.screenBrightness = if (useBrightnessOverride) {
                            brightness.coerceIn(0.05f, 1.0f)
                        } else {
                            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        }
                        window.attributes = lp
                    }
                )
            }
        }
    }
}

@Composable
private fun GameTurboApp(
    onApplyWindowSettings: (Boolean, Boolean, Float) -> Unit,
    viewModel: GameTurboViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemControlState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.globalSettings) {
        onApplyWindowSettings(
            state.globalSettings.keepScreenOnInApp,
            state.globalSettings.useWindowBrightnessOverride,
            state.globalSettings.windowBrightness
        )
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val destinations = remember {
        listOf(
            NavDestinationItem(
                route = TurboRoute.Space,
                labelRes = R.string.nav_space,
                selectedIcon = Icons.Filled.SportsEsports,
                unselectedIcon = Icons.Outlined.SportsEsports,
                testTag = "nav_space"
            ),
            NavDestinationItem(
                route = TurboRoute.Telemetry,
                labelRes = R.string.nav_telemetry,
                selectedIcon = Icons.Filled.MonitorHeart,
                unselectedIcon = Icons.Outlined.MonitorHeart,
                testTag = "nav_telemetry"
            ),
            NavDestinationItem(
                route = TurboRoute.Tuning,
                labelRes = R.string.nav_tuning,
                selectedIcon = Icons.Filled.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_tuning"
            ),
            NavDestinationItem(
                route = TurboRoute.Arena,
                labelRes = R.string.nav_arena,
                selectedIcon = Icons.Filled.Bolt,
                unselectedIcon = Icons.Outlined.Bolt,
                testTag = "nav_arena"
            )
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateTo: (TurboRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = ObsidianSurface) {
                        destinations.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(item.route::class)
                            } == true
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        destinations.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(item.route::class)
                            } == true
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TurboRoute.Space,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<TurboRoute.Space> {
                        SpaceScreen(
                            state = state,
                            onLaunchGame = viewModel::launchGameWithTurbo,
                            onTogglePinApp = viewModel::togglePinApp,
                            onSaveGameProfile = viewModel::saveGameProfile,
                            onSelectGlobalMode = viewModel::selectGlobalMode,
                            onRefreshApps = viewModel::refreshInstalledApps
                        )
                    }
                    composable<TurboRoute.Telemetry> {
                        TelemetryScreen(
                            state = state,
                            onMeasurePing = viewModel::measurePing
                        )
                    }
                    composable<TurboRoute.Tuning> {
                        TuningScreen(
                            state = state,
                            onSelectMode = viewModel::selectGlobalMode,
                            onSetDndEnabled = viewModel::setDndEnabled,
                            onOpenDndSettings = viewModel::openDndAccessSettings,
                            onSetMediaVolume = viewModel::setMediaVolumePercent,
                            onUpdateGlobalSettings = viewModel::updateGlobalSettings
                        )
                    }
                    composable<TurboRoute.Arena> {
                        ArenaScreen(
                            state = state,
                            onRecordReaction = viewModel::recordReactionAttempt,
                            onUpdatePeakTouchHz = viewModel::updatePeakTouchHz,
                            onClearStats = viewModel::clearArenaStats
                        )
                    }
                }
            }
        }
    }
}
