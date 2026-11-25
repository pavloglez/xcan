package com.pavloglez.xcan

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SsidChart
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.HwBottomNav
import com.pavloglez.xcan.core.ui.components.HwNavTab
import com.pavloglez.xcan.core.ui.components.HwTopBar
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanDuration
import com.pavloglez.xcan.core.ui.theme.XCanEasing
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.canbus.CanBusRoute as CanBusScreen
import com.pavloglez.xcan.feature.config.ConfigRoute as ConfigScreen
import com.pavloglez.xcan.feature.dashboard.DashboardRoute as DashboardScreen
import com.pavloglez.xcan.feature.diagnostics.DiagnosticsRoute as DiagnosticsScreen
import com.pavloglez.xcan.feature.logging.LogSessionDetailRoute as LogSessionDetailScreen
import com.pavloglez.xcan.feature.logging.LogSessionsRoute as LogSessionsScreen
import com.pavloglez.xcan.feature.maintenance.MaintenanceRoute as MaintenanceScreen

@Composable
fun XCanAppShell(
    activeCar: CarProfile?,
    allCars: List<CarProfile>,
    isConnected: Boolean,
    isRecording: Boolean,
    linkMetrics: LinkMetrics,
    onSelectCar: (String) -> Unit,
    onAddCar: (make: String, model: String, year: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val routeString = currentDestination?.route.orEmpty()

    var showVehicleModal by remember { mutableStateOf(false) }

    val navTabs = remember {
        listOf(
            HwNavTab("[01]", "DASH", Icons.Filled.Speed, "nav_tab_dash"),
            HwNavTab("[02]", "LOGS", Icons.Filled.SsidChart, "nav_tab_logs"),
            HwNavTab("[03]", "DTC", Icons.Filled.Troubleshoot, "nav_tab_dtc"),
            HwNavTab("[04]", "CONF", Icons.Filled.Tune, "nav_tab_conf")
        )
    }

    val isSubRoute = routeString.contains("LogSessionDetailRoute") ||
        routeString.contains("CanBusRoute") ||
        routeString.contains("MaintenanceRoute")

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
                protocolShort = linkMetrics.protocolName,
                supplyVoltage = linkMetrics.supplyVoltage,
                onCarSwitchClick = { showVehicleModal = true },
                onBackClick = if (isSubRoute) {
                    { navController.popBackStack() }
                } else {
                    null
                },
                modifier = Modifier.statusBarsPadding()
            )
        },
        bottomBar = {
            if (!isSubRoute) {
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
                    fadeIn(tween(XCanDuration.Standard, easing = XCanEasing.EaseOut)) +
                        scaleIn(
                            initialScale = XCanTokens.NavEnterScale,
                            animationSpec = tween(XCanDuration.Standard, easing = XCanEasing.EaseOut)
                        )
                },
                exitTransition = {
                    fadeOut(tween(XCanDuration.Fast, easing = XCanEasing.EaseOut))
                },
                popEnterTransition = {
                    fadeIn(tween(XCanDuration.Standard, easing = XCanEasing.EaseOut)) +
                        scaleIn(
                            initialScale = XCanTokens.NavEnterScale,
                            animationSpec = tween(XCanDuration.Standard, easing = XCanEasing.EaseOut)
                        )
                },
                popExitTransition = {
                    fadeOut(tween(XCanDuration.Fast, easing = XCanEasing.EaseOut))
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
        }
    }

    if (showVehicleModal) {
        VehicleRegistryDialog(
            cars = allCars,
            activeCarId = activeCar?.id,
            onSelectCar = { id ->
                onSelectCar(id)
                showVehicleModal = false
            },
            onAddCar = { make, model, year ->
                onAddCar(make, model, year)
                showVehicleModal = false
            },
            onDismiss = { showVehicleModal = false }
        )
    }
}

@Composable
private fun VehicleRegistryDialog(
    cars: List<CarProfile>,
    activeCarId: String?,
    onSelectCar: (String) -> Unit,
    onAddCar: (String, String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var addingMode by remember { mutableStateOf(cars.isEmpty()) }
    var make by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("2020") }

    Dialog(onDismissRequest = onDismiss) {
        ChassisPanel(
            showCrosshairs = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleHeader(
                    indexTag = "[CHASSIS]",
                    title = if (addingMode) "REGISTER VEHICLE" else "SELECT ACTIVE CHASSIS",
                    trailingText = "${cars.size} SAVED"
                )

                if (!addingMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        cars.forEach { car ->
                            val selected = car.id == activeCarId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(XCanTokens.CornerSmall))
                                    .background(if (selected) ChassisHigh else ChassisLowest)
                                    .border(
                                        XCanTokens.BorderHairline,
                                        if (selected) Vermilion else GridGray,
                                        RoundedCornerShape(XCanTokens.CornerSmall)
                                    )
                                    .clickable { onSelectCar(car.id) }
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = car.name.uppercase(),
                                        style = TelemetryType.LabelLg,
                                        color = Chalk
                                    )
                                    Text(
                                        text = "ODO: ${car.odometerKm} KM",
                                        style = TelemetryType.LabelSm,
                                        color = SubGridText
                                    )
                                }
                                if (selected) {
                                    Text(
                                        text = "[ACTIVE]",
                                        style = TelemetryType.LabelSm,
                                        color = Vermilion
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TactileKey(
                            label = "NEW VEHICLE",
                            variant = TactileKeyVariant.VERMILION,
                            onClick = { addingMode = true },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKey(
                            label = "CLOSE",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                        label = { Text("MODEL YEAR", style = TelemetryType.LabelSm) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = make,
                        onValueChange = { make = it },
                        label = { Text("MAKE (E.G. MAZDA)", style = TelemetryType.LabelSm) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("MODEL (E.G. 3 2.5L)", style = TelemetryType.LabelSm) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TactileKey(
                            label = "SAVE",
                            variant = TactileKeyVariant.VERMILION,
                            enabled = make.isNotBlank() && model.isNotBlank() && (yearText.toIntOrNull() != null),
                            onClick = {
                                val yr = yearText.toIntOrNull() ?: 2020
                                onAddCar(make.trim(), model.trim(), yr)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TactileKey(
                            label = "CANCEL",
                            onClick = {
                                if (cars.isNotEmpty()) addingMode = false else onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
