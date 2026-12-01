package com.pavloglez.xcan.feature.canbus

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pavloglez.xcan.core.data.CanExportFormat
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.HwToastBanner
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.pressBounce
import com.pavloglez.xcan.core.ui.components.rememberReducedMotion
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLow
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.canbus.presentation.CanBusEffect
import com.pavloglez.xcan.feature.canbus.presentation.CanBusIntent
import com.pavloglez.xcan.feature.canbus.presentation.CanBusTab
import com.pavloglez.xcan.feature.canbus.presentation.CanBusUiState
import com.pavloglez.xcan.feature.canbus.presentation.CanBusViewModel
import com.pavloglez.xcan.feature.canbus.ui.CanCapturesContent
import com.pavloglez.xcan.feature.canbus.ui.CanScanAndMonitorContent
import com.pavloglez.xcan.feature.canbus.ui.CanTxConsoleContent
import kotlinx.coroutines.delay

@Composable
fun CanBusRoute(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CanBusViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingExport by remember { mutableStateOf<Pair<String, CanExportFormat>?>(null) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val req = pendingExport
        pendingExport = null
        if (uri != null && req != null) {
            val stream = context.contentResolver.openOutputStream(uri)
            if (stream != null) {
                viewModel.exportToStream(req.first, req.second, stream)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is CanBusEffect.ShowMessage -> bannerMessage = effect.message
                is CanBusEffect.LaunchExportFilePicker -> {
                    pendingExport = effect.sessionId to effect.format
                    exportLauncher.launch(effect.suggestedFileName)
                }
            }
        }
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(3200L)
            bannerMessage = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        CanBusScreen(
            state = state,
            snackbarHostState = snackbarHostState,
            onIntent = viewModel::onIntent,
            onBackClick = onBackClick
        )

        if (state.pendingDeleteSessionId == null) {
            HwToastBanner(
                visible = bannerMessage != null,
                message = bannerMessage.orEmpty(),
                onDismiss = { bannerMessage = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = XCanTokens.ScreenMargin, vertical = 12.dp)
            )
        }
    }
}

@Composable
fun CanBusScreen(
    state: CanBusUiState,
    onIntent: (CanBusIntent) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    var showArmDialog by remember { mutableStateOf(false) }

    if (showArmDialog) {
        ArmTxHardwareDialog(
            onDismiss = { showArmDialog = false },
            onConfirmArm = { token ->
                showArmDialog = false
                onIntent(CanBusIntent.ArmTransmitter(token))
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ChassisSurface,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChassisSurface)
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CanModeSelectorStrip(
                    selectedTab = state.selectedTab,
                    onSelectTab = { onIntent(CanBusIntent.SelectTab(it)) }
                )

                when (state.selectedTab) {
                    CanBusTab.ECU_MAP -> CanScanAndMonitorContent(
                        state = state,
                        showTopology = true,
                        onIntent = onIntent,
                        modifier = Modifier.weight(1f)
                    )
                    CanBusTab.MONITOR -> CanScanAndMonitorContent(
                        state = state,
                        showTopology = false,
                        onIntent = onIntent,
                        modifier = Modifier.weight(1f)
                    )
                    CanBusTab.TX_CONSOLE -> CanTxConsoleContent(
                        state = state,
                        onIntent = onIntent,
                        onRequestArmDialog = { showArmDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    CanBusTab.CAPTURES -> CanCapturesContent(
                        state = state,
                        onIntent = onIntent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HwToastBanner(
                visible = state.pendingDeleteSessionId != null,
                message = "CAN CAPTURE REMOVED",
                actionLabel = "UNDO",
                onAction = { onIntent(CanBusIntent.UndoDeleteSession) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = XCanTokens.ScreenMargin, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun CanModeSelectorStrip(
    selectedTab: CanBusTab,
    onSelectTab: (CanBusTab) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val entries = listOf(
        CanBusTab.ECU_MAP to "[01] SCAN",
        CanBusTab.MONITOR to "[02] SNIFF",
        CanBusTab.TX_CONSOLE to "[03] TX/UDS",
        CanBusTab.CAPTURES to "[04] LOGS"
    )
    val selectedIndex = entries.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(ChassisLow)
        ) {
            val slotWidth = maxWidth / entries.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = if (reducedMotion) snap() else XCanSprings.defaultUi(visibilityThreshold = 0.5.dp),
                label = "canTabIndicator"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .heightIn(min = 46.dp)
            ) {
                entries.forEachIndexed { idx, (tab, label) ->
                    val isSelected = tab == selectedTab
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 46.dp)
                            .minimumInteractiveComponentSize()
                            .background(if (isSelected) ChassisHigh else ChassisLow)
                            .pressBounce(interaction)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab
                            ) { onSelectTab(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (idx < entries.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(XCanTokens.BorderHairline)
                                    .fillMaxHeight()
                                    .align(Alignment.CenterEnd)
                                    .background(GridGray)
                            )
                        }
                        Text(
                            text = label,
                            style = TelemetryType.LabelMd,
                            color = if (isSelected) Chalk else SubGridText,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .height(2.dp)
                    .align(Alignment.BottomStart)
                    .background(Vermilion)
            )
        }
        HorizontalDivider(color = GridGray, thickness = XCanTokens.BorderHairline)
    }
}

@Composable
private fun ArmTxHardwareDialog(
    onDismiss: () -> Unit,
    onConfirmArm: (String) -> Unit
) {
    var confirmInput by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        ChassisPanel(
            accentBorderColor = Vermilion,
            showCrosshairs = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleHeader(indexTag = "[!]", title = "ARM ACTIVE CAN / UDS TRANSMIT")
                Text(
                    text = "Transmitting frames onto a live vehicle CAN bus can trigger ECU faults or actuators. Ensure vehicle is stationary (0 km/h). Type ARM to unlock.",
                    style = TelemetryType.BodySm,
                    color = Chalk
                )
                OutlinedTextField(
                    value = confirmInput,
                    onValueChange = { confirmInput = it.uppercase() },
                    label = { Text("TYPE ARM", style = TelemetryType.LabelSm) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TactileKey(
                        label = "CANCEL",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    TactileKey(
                        label = "UNLOCK TX",
                        variant = TactileKeyVariant.VERMILION,
                        enabled = confirmInput == "ARM",
                        onClick = { onConfirmArm(confirmInput) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
