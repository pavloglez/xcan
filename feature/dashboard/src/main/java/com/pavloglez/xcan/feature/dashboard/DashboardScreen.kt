package com.pavloglez.xcan.feature.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.bluetooth.ScannedDevice
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.TelemetryFrame
import com.pavloglez.xcan.core.ui.R
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.ChassisVehicleItem
import com.pavloglez.xcan.core.ui.components.ChassisVehicleSheet
import com.pavloglez.xcan.core.ui.components.HwToastBanner
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.WireframeSpeedDial
import com.pavloglez.xcan.core.ui.components.bounceClick
import com.pavloglez.xcan.core.ui.components.rememberReducedMotion
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.dashboard.presentation.CarProfileViewModel
import com.pavloglez.xcan.feature.dashboard.presentation.ConnectionViewModel
import com.pavloglez.xcan.feature.dashboard.presentation.DashboardEffect
import com.pavloglez.xcan.feature.dashboard.presentation.DashboardUIState
import com.pavloglez.xcan.feature.dashboard.presentation.DashboardViewModel
import com.pavloglez.xcan.feature.dashboard.presentation.LoggingViewModel
import com.pavloglez.xcan.feature.dashboard.ui.DashboardConfigBottomSheet
import com.pavloglez.xcan.feature.dashboard.ui.StandardTelemetryContent
import com.pavloglez.xcan.feature.dashboard.ui.TrackModeContent
import kotlinx.coroutines.delay

private enum class GarageSheetPurpose {
    SELECT,
    ADD_NEW,
    SELECT_FOR_LOGGING
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardRoute(
    viewModel: DashboardViewModel = hiltViewModel(),
    connectionViewModel: ConnectionViewModel = hiltViewModel(),
    carProfileViewModel: CarProfileViewModel = hiltViewModel(),
    loggingViewModel: LoggingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val dashboardState by viewModel.state.collectAsStateWithLifecycle()
    val connectionState by connectionViewModel.state.collectAsStateWithLifecycle()
    val carState by carProfileViewModel.state.collectAsStateWithLifecycle()
    val loggingViewState by loggingViewModel.state.collectAsStateWithLifecycle()

    var bannerMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is DashboardEffect.ShowToast -> bannerMessage = effect.message
            }
        }
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(3200L)
            bannerMessage = null
        }
    }

    val state = remember(dashboardState, connectionState, carState, loggingViewState) {
        DashboardUIState(
            connectionStatus = connectionState.connectionStatus,
            telemetry = if (connectionState.isConnected || dashboardState.isFrozen) dashboardState.telemetry else null,
            connectionLogs = connectionState.connectionLogs,
            discoveredDevices = connectionState.discoveredDevices,
            isScanning = connectionState.isScanning,
            cars = carState.cars,
            activeCar = carState.activeCar,
            useMetric = dashboardState.useMetric,
            supportedSensors = dashboardState.supportedSensors,
            sensorScanStatus = dashboardState.sensorScanStatus,
            selectedSensors = dashboardState.selectedSensors,
            allKnownSensors = dashboardState.allKnownSensors,
            loggingState = loggingViewState.loggingState,
            isTrackMode = dashboardState.isTrackMode,
            isFrozen = dashboardState.isFrozen,
            linkMetrics = dashboardState.linkMetrics,
            sessionPeaks = dashboardState.sessionPeaks,
            sessionMins = dashboardState.sessionMins,
            mafTraceSamples = dashboardState.mafTraceSamples,
            geoFix = dashboardState.geoFix,
            motion = dashboardState.motion,
            estimatedGear = dashboardState.estimatedGear,
            trackSession = dashboardState.trackSession,
            isVirtualSession = connectionState.isVirtualSession || dashboardState.isVirtualSession
        )
    }

    var showDeviceScanDialog by remember { mutableStateOf(false) }
    var hasBlePermissionState by remember { mutableStateOf(hasBlePermissions(context)) }
    var garageSheetPurpose by remember { mutableStateOf<GarageSheetPurpose?>(null) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showConfigSheet by remember { mutableStateOf(false) }

    val configSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val blePermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
    }

    val permissionBluetoothRequiredStr = stringResource(R.string.permission_bluetooth_required)
    val virtualLoggingDisabledStr = stringResource(R.string.toast_virtual_logging_disabled)
    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            result[Manifest.permission.BLUETOOTH_SCAN] == true &&
                result[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        }
        hasBlePermissionState = granted
        if (granted) {
            showDeviceScanDialog = true
            connectionViewModel.startScanning()
        } else {
            bannerMessage = permissionBluetoothRequiredStr
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            viewModel.refreshLocationSubscription()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DashboardScreen(
            state = state,
            onConnect = {
                val hasBle = hasBlePermissions(context)
                hasBlePermissionState = hasBle
                showDeviceScanDialog = true
                if (hasBle) {
                    connectionViewModel.startScanning()
                }
            },
            onDisconnect = { connectionViewModel.disconnect() },
            onShowCarSelect = { garageSheetPurpose = GarageSheetPurpose.SELECT },
            onShowLogs = { showLogsDialog = true },
            onShowConfig = { showConfigSheet = true },
            onStartLog = {
                if (state.isVirtualSession) {
                    bannerMessage = virtualLoggingDisabledStr
                } else {
                    val car = state.activeCar
                    if (car != null) {
                        loggingViewModel.startLogging(car.id, car.name)
                    } else if (state.cars.isNotEmpty()) {
                        garageSheetPurpose = GarageSheetPurpose.SELECT_FOR_LOGGING
                    } else {
                        garageSheetPurpose = GarageSheetPurpose.ADD_NEW
                    }
                }
            },
            onPauseLog = { loggingViewModel.pauseLogging() },
            onResumeLog = { loggingViewModel.resumeLogging() },
            onStopLog = { loggingViewModel.stopLogging() },
            onToggleTrackMode = { viewModel.toggleTrackMode() },
            onToggleFreezeFrame = { viewModel.toggleFreezeFrame() },
            onMarkLap = { viewModel.markLap() },
            onPitIn = { viewModel.pitIn() },
            onRequestLocation = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        )

        HwToastBanner(
            visible = bannerMessage != null,
            message = bannerMessage.orEmpty(),
            onDismiss = { bannerMessage = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = XCanTokens.ScreenMargin, vertical = 12.dp)
        )
    }

    if (showDeviceScanDialog) {
        BleScannerDialog(
            devices = state.discoveredDevices,
            isScanning = state.isScanning,
            hasBlePermission = hasBlePermissionState,
            onRequestBlePermission = {
                blePermissionLauncher.launch(blePermissions.toTypedArray())
            },
            onDeviceClick = { mac ->
                connectionViewModel.connect(mac)
                showDeviceScanDialog = false
            },
            onVirtualConnect = {
                connectionViewModel.connectVirtual()
                showDeviceScanDialog = false
            },
            onDismiss = {
                connectionViewModel.stopScanning()
                showDeviceScanDialog = false
            }
        )
    }

    val activeSheetPurpose = garageSheetPurpose
    if (activeSheetPurpose != null) {
        val vehicleItems = remember(state.cars) {
            state.cars.map { car ->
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
        val loggingSubtitle = if (activeSheetPurpose == GarageSheetPurpose.SELECT_FOR_LOGGING) {
            stringResource(R.string.sheet_subtitle_select_vehicle_logging)
        } else {
            null
        }
        ChassisVehicleSheet(
            vehicles = vehicleItems,
            activeVehicleId = state.activeCar?.id,
            subtitle = loggingSubtitle,
            startInAddMode = activeSheetPurpose == GarageSheetPurpose.ADD_NEW,
            onSelectVehicle = { selected ->
                carProfileViewModel.selectCar(selected.id)
                if (activeSheetPurpose == GarageSheetPurpose.SELECT_FOR_LOGGING) {
                    loggingViewModel.startLogging(selected.id, selected.name)
                }
                garageSheetPurpose = null
            },
            onAddVehicle = { make, model, year ->
                carProfileViewModel.addCar(make, model, year)
                garageSheetPurpose = null
            },
            onDismiss = { garageSheetPurpose = null }
        )
    }

    if (showLogsDialog) {
        RawCommTerminalDialog(
            logs = state.connectionLogs,
            onDismiss = { showLogsDialog = false }
        )
    }

    if (showConfigSheet) {
        val sensorList = state.supportedSensors.ifEmpty { state.allKnownSensors }
        DashboardConfigBottomSheet(
            allSensors = sensorList,
            selectedPids = state.selectedSensors,
            sensorScanStatus = state.sensorScanStatus,
            isConnected = state.isConnected,
            sheetState = configSheetState,
            onToggleSensor = { pid, enabled ->
                val updated = if (enabled) state.selectedSensors + pid else state.selectedSensors - pid
                viewModel.setSelectedSensors(updated)
            },
            onRescan = { viewModel.scanSensors(forceRescan = true) },
            onDismiss = { showConfigSheet = false }
        )
    }
}

@Composable
fun DashboardScreen(
    state: DashboardUIState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onShowCarSelect: () -> Unit,
    onShowLogs: () -> Unit,
    onShowConfig: () -> Unit,
    onStartLog: () -> Unit,
    onPauseLog: () -> Unit,
    onResumeLog: () -> Unit,
    onStopLog: () -> Unit,
    onToggleTrackMode: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleFreezeFrame: () -> Unit = {},
    onMarkLap: () -> Unit = {},
    onPitIn: () -> Unit = {},
    onRequestLocation: () -> Unit = {}
) {
    val standardScrollState = rememberScrollState()
    val trackScrollState = rememberScrollState()
    val reducedMotion = rememberReducedMotion()

    BackHandler(enabled = state.isTrackMode) {
        onPitIn()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChassisSurface)
    ) {
        AnimatedContent(
            targetState = state.isTrackMode,
            transitionSpec = {
                val spec = if (reducedMotion) snap() else XCanSprings.defaultUi<Float>()
                fadeIn(spec) togetherWith fadeOut(spec)
            },
            label = "dashboardTrackModeTransition"
        ) { inTrackMode ->
            if (inTrackMode) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(trackScrollState)
                        .padding(
                            horizontal = XCanTokens.ScreenMargin,
                            vertical = XCanTokens.SpaceMd
                        )
                ) {
                    TrackModeContent(
                        state = state,
                        onMarkLap = onMarkLap,
                        onPitIn = onPitIn
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(standardScrollState)
                        .padding(
                            horizontal = XCanTokens.ScreenMargin,
                            vertical = XCanTokens.SpaceMd
                        )
                ) {
                    StandardTelemetryContent(
                        state = state,
                        onConnect = onConnect,
                        onDisconnect = onDisconnect,
                        onShowCarSelect = onShowCarSelect,
                        onShowLogs = onShowLogs,
                        onShowConfig = onShowConfig,
                        onStartLog = onStartLog,
                        onPauseLog = onPauseLog,
                        onResumeLog = onResumeLog,
                        onStopLog = onStopLog,
                        onToggleTrackMode = onToggleTrackMode,
                        onToggleFreezeFrame = onToggleFreezeFrame,
                        onRequestLocation = onRequestLocation
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

/**
 * Hardware-styled circular telemetry dial maintaining orientation-compensated rotation support.
 */
@Composable
fun TelemetryDial(
    title: String,
    value: Float,
    maxValue: Float,
    label: String,
    color: Color = Vermilion,
    rotationAngle: Float = 0f,
    modifier: Modifier = Modifier
) {
    ChassisPanel(
        modifier = modifier.graphicsLayer { rotationZ = rotationAngle }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = title, style = TelemetryType.LabelMd, color = color)
            WireframeSpeedDial(
                value = value,
                maxValue = maxValue,
                unit = label,
                dialSize = 124.dp
            )
        }
    }
}

private fun hasBlePermissions(context: android.content.Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
internal fun BleScannerDialog(
    devices: List<ScannedDevice>,
    isScanning: Boolean,
    onDeviceClick: (String) -> Unit,
    onVirtualConnect: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hasBlePermission: Boolean = true,
    onRequestBlePermission: () -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss) {
        ChassisPanel(showCrosshairs = true, modifier = modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleHeader(
                    indexTag = "[BLE]",
                    title = "OBD-II ADAPTER SCAN",
                    trailingText = when {
                        !hasBlePermission -> "PERM REQ"
                        isScanning -> "SCANNING..."
                        else -> "IDLE"
                    },
                    trailingColor = when {
                        !hasBlePermission -> Amber
                        isScanning -> RacingGreen
                        else -> SubGridText
                    }
                )
                if (!hasBlePermission) {
                    Text(
                        text = stringResource(R.string.msg_ble_permission_needed_for_physical),
                        style = TelemetryType.BodySm,
                        color = SubGridText
                    )
                    TactileKey(
                        label = stringResource(R.string.btn_enable_ble_scan),
                        icon = Icons.Filled.Bluetooth,
                        compact = true,
                        testTag = "btn_enable_ble_scan",
                        onClick = onRequestBlePermission,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (devices.isEmpty()) {
                    Text(
                        text = "SEARCHING FOR ELM327 / STN / VLINKER TRANSPONDERS...",
                        style = TelemetryType.BodySm,
                        color = SubGridText
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(devices, key = { it.macAddress }) { device ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(XCanTokens.CornerSmall))
                                    .background(ChassisLowest)
                                    .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerSmall))
                                    .bounceClick(
                                        role = Role.Button,
                                        onClick = { onDeviceClick(device.macAddress) }
                                    )
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(device.name.uppercase(), style = TelemetryType.LabelLg, color = Chalk)
                                    Text(device.macAddress, style = TelemetryType.LabelSm, color = SubGridText)
                                }
                                Text("[LINK]", style = TelemetryType.LabelSm, color = Vermilion)
                            }
                        }
                    }
                }

                HorizontalDivider(color = GridGray, thickness = XCanTokens.BorderHairline)

                ModuleHeader(
                    indexTag = "[SIM]",
                    title = "VIRTUAL DEMO ADAPTER",
                    trailingText = "OFFLINE READY",
                    trailingColor = Amber
                )
                Text(
                    text = stringResource(R.string.subtitle_virtual_adapter),
                    style = TelemetryType.LabelSm,
                    color = SubGridText
                )
                TactileKey(
                    label = stringResource(R.string.btn_connect_virtual_adapter),
                    icon = Icons.Filled.Memory,
                    variant = TactileKeyVariant.AMBER,
                    testTag = "btn_connect_virtual_adapter",
                    onClick = onVirtualConnect,
                    modifier = Modifier.fillMaxWidth()
                )

                TactileKey(
                    label = "CLOSE SCANNER",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun RawCommTerminalDialog(
    logs: List<String>,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ChassisPanel(
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleHeader(
                    indexTag = "[>]",
                    title = "ELM327 / CAN RAW CONSOLE",
                    trailingText = "${logs.size} LINES"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                        .background(ChassisLowest)
                        .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                        .padding(8.dp)
                ) {
                    if (logs.isEmpty()) {
                        Text("NO SERIAL TRAFFIC RECORDED.", style = TelemetryType.BodySm, color = SubGridText)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            items(logs.takeLast(80)) { line ->
                                Text(
                                    text = line,
                                    style = TelemetryType.BodySm,
                                    color = if (line.startsWith("TX")) Vermilion else Chalk
                                )
                            }
                        }
                    }
                }
                TactileKey(
                    label = "CLOSE CONSOLE",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardScreenPreview() {
    XCanTheme {
        DashboardScreen(
            state = DashboardUIState(
                connectionStatus = ConnectionStatus.CONNECTED,
                activeCar = CarProfile("1", "2018 Mazda 3", "Mazda", "3 2.5L", 2018, true, 94120),
                useMetric = true,
                telemetry = TelemetryFrame(
                    id = "1",
                    timestampMs = 1L,
                    sensors = mapOf(
                        "010C" to 2480f,
                        "010D" to 74f,
                        "0104" to 42f,
                        "0105" to 89f,
                        "010F" to 26f,
                        "0110" to 18.4f
                    )
                ),
                mafTraceSamples = listOf(12f, 15f, 14f, 19f, 22f, 18.4f),
                estimatedGear = "4"
            ),
            onConnect = {},
            onDisconnect = {},
            onShowCarSelect = {},
            onShowLogs = {},
            onShowConfig = {},
            onStartLog = {},
            onPauseLog = {},
            onResumeLog = {},
            onStopLog = {},
            onToggleTrackMode = {}
        )
    }
}
