package com.pavloglez.xcan

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SsidChart
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.ui.components.ChassisVehicleItem
import com.pavloglez.xcan.core.ui.components.ChassisVehicleSheet
import com.pavloglez.xcan.core.ui.components.HwBottomNav
import com.pavloglez.xcan.core.ui.components.HwNavTab
import com.pavloglez.xcan.core.ui.components.HwTopBar
import com.pavloglez.xcan.core.ui.components.rememberReducedMotion
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.XCanEasing
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.feature.canbus.CanBusRoute as CanBusScreen
import com.pavloglez.xcan.feature.config.ConfigRoute as ConfigScreen
import com.pavloglez.xcan.feature.dashboard.DashboardRoute as DashboardScreen
import com.pavloglez.xcan.feature.diagnostics.DiagnosticsRoute as DiagnosticsScreen
import com.pavloglez.xcan.feature.logging.LogSessionDetailRoute as LogSessionDetailScreen
import com.pavloglez.xcan.feature.logging.LogSessionsRoute as LogSessionsScreen
import com.pavloglez.xcan.feature.maintenance.MaintenanceRoute as MaintenanceScreen

private fun String?.isSubRouteDestination(): Boolean {
    val r = this.orEmpty()
    return r.contains("LogSessionDetailRoute") ||
        r.contains("CanBusRoute") ||
        r.contains("MaintenanceRoute")
}

@Composable
fun XCanAppShell(
    activeCar: CarProfile?,
    allCars: List<CarProfile>,
    isConnected: Boolean,
    isRecording: Boolean,
    linkMetrics: LinkMetrics,
    onSelectCar: (String) -> Unit,
    onAddCar: (make: String, model: String, year: Int) -> Unit,
    modifier: Modifier = Modifier,
    isVirtualSession: Boolean = false
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val routeString = currentDestination?.route.orEmpty()
    val reducedMotion = rememberReducedMotion()

    var showVehicleSheet by remember { mutableStateOf(false) }

    val navTabs = remember {
        listOf(
            HwNavTab("[01]", "DASH", Icons.Filled.Speed, "nav_tab_dash"),
            HwNavTab("[02]", "LOGS", Icons.Filled.SsidChart, "nav_tab_logs"),
            HwNavTab("[03]", "DTC", Icons.Filled.Troubleshoot, "nav_tab_dtc"),
            HwNavTab("[04]", "CONF", Icons.Filled.Tune, "nav_tab_conf")
        )
    }

    val isSubRoute = routeString.isSubRouteDestination()

    val screenTitle = when {
        routeString.contains("LogSessionDetailRoute") -> "SESSION LOG"
        routeString.contains("LogSessionsRoute") -> "TELEMETRY LOGS"
        routeString.contains("DiagnosticsRoute") -> "DIAGNOSTICS"
        routeString.contains("CanBusRoute") -> "CAN BUS SCAN"
        routeString.contains("MaintenanceRoute") -> "SERVICE REGISTRY"
        routeString.contains("ConfigRoute") -> "SYSTEM CONF"
        else -> "LIVE DASH"
    }

    val selectedTabIndex = when {
        currentDestination?.hierarchy?.any { it.route?.contains("LogSessionsRoute") == true } == true -> 1
        currentDestination?.hierarchy?.any { it.route?.contains("DiagnosticsRoute") == true } == true -> 2
        currentDestination?.hierarchy?.any {
            val r = it.route.orEmpty()
            r.contains("ConfigRoute") || r.contains("MaintenanceRoute")
        } == true -> 3
        else -> 0
    }

    val carLabel = activeCar?.let { "${it.year} ${it.make} ${it.model}" } ?: "NO VEHICLE"

    val vehicleItems = remember(allCars) {
        allCars.map { car ->
            ChassisVehicleItem(
                id = car.id,
                name = car.name,
                year = car.year,
                make = car.make,
                model = car.model,
                odometerKm = car.odometerKm
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ChassisSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            HwTopBar(
                screenTitle = screenTitle,
                activeCarLabel = carLabel,
                isConnected = isConnected,
                isRecording = isRecording,
                isVirtualSession = isVirtualSession,
                protocolShort = linkMetrics.protocolName,
                supplyVoltage = linkMetrics.supplyVoltage,
                onCarSwitchClick = { showVehicleSheet = true },
                onBackClick = if (isSubRoute) {
                    { navController.popBackStack() }
                } else {
                    null
                },
                modifier = Modifier.statusBarsPadding()
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = !isSubRoute,
                enter = if (reducedMotion) {
                    fadeIn(tween(140))
                } else {
                    expandVertically(animationSpec = XCanSprings.defaultUi()) + fadeIn(XCanSprings.defaultUi())
                },
                exit = if (reducedMotion) {
                    fadeOut(tween(120))
                } else {
                    shrinkVertically(animationSpec = XCanSprings.defaultUi()) + fadeOut(tween(140))
                }
            ) {
                HwBottomNav(
                    tabs = navTabs,
                    selectedIndex = selectedTabIndex,
                    onSelect = { idx ->
                        val target: Any = when (idx) {
                            0 -> DashboardRoute
                            1 -> LogSessionsRoute
                            2 -> DiagnosticsRoute
                            3 -> ConfigRoute
                            else -> DashboardRoute
                        }
                        navController.navigate(target) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = DashboardRoute,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    if (!reducedMotion && targetState.destination.route.isSubRouteDestination()) {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = XCanSprings.defaultUi(visibilityThreshold = IntOffset(1, 1))
                        ) + fadeIn(animationSpec = XCanSprings.defaultUi())
                    } else {
                        fadeIn(tween(140, easing = XCanEasing.EaseOut))
                    }
                },
                exitTransition = {
                    if (!reducedMotion && targetState.destination.route.isSubRouteDestination()) {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = XCanSprings.defaultUi(visibilityThreshold = IntOffset(1, 1)),
                            targetOffset = { it / 4 }
                        ) + fadeOut(tween(140, easing = XCanEasing.EaseOut))
                    } else {
                        fadeOut(tween(120, easing = XCanEasing.EaseOut))
                    }
                },
                popEnterTransition = {
                    if (!reducedMotion && initialState.destination.route.isSubRouteDestination()) {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = XCanSprings.defaultUi(visibilityThreshold = IntOffset(1, 1)),
                            initialOffset = { it / 4 }
                        ) + fadeIn(animationSpec = XCanSprings.defaultUi())
                    } else {
                        fadeIn(tween(140, easing = XCanEasing.EaseOut))
                    }
                },
                popExitTransition = {
                    if (!reducedMotion && initialState.destination.route.isSubRouteDestination()) {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = XCanSprings.defaultUi(visibilityThreshold = IntOffset(1, 1))
                        ) + fadeOut(tween(140, easing = XCanEasing.EaseOut))
                    } else {
                        fadeOut(tween(120, easing = XCanEasing.EaseOut))
                    }
                }
            ) {
                composable<DashboardRoute> {
                    DashboardScreen()
                }
                composable<LogSessionsRoute> {
                    LogSessionsScreen(
                        onSessionClick = { sessionId ->
                            navController.navigate(LogSessionDetailRoute(sessionId = sessionId))
                        }
                    )
                }
                composable<LogSessionDetailRoute> { backStack ->
                    val route = backStack.toRoute<LogSessionDetailRoute>()
                    LogSessionDetailScreen(sessionId = route.sessionId)
                }
                composable<DiagnosticsRoute> {
                    DiagnosticsScreen(
                        onOpenCanBus = { navController.navigate(CanBusRoute) }
                    )
                }
                composable<CanBusRoute> {
                    CanBusScreen(
                        onBackClick = { navController.popBackStack() }
                    )
                }
                composable<ConfigRoute> {
                    ConfigScreen(
                        onOpenMaintenance = { navController.navigate(MaintenanceRoute) },
                        onOpenCanBus = { navController.navigate(CanBusRoute) }
                    )
                }
                composable<MaintenanceRoute> {
                    MaintenanceScreen()
                }
            }

            // Mechanical Zero-Glass scroll-edge separation mask under HwTopBar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ChassisLowest.copy(alpha = 0.65f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }

    if (showVehicleSheet) {
        ChassisVehicleSheet(
            vehicles = vehicleItems,
            activeVehicleId = activeCar?.id,
            onSelectVehicle = { car ->
                onSelectCar(car.id)
                showVehicleSheet = false
            },
            onAddVehicle = { make, model, year ->
                onAddCar(make, model, year)
                showVehicleSheet = false
            },
            onDismiss = { showVehicleSheet = false }
        )
    }
}
