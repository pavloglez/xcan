package com.pavloglez.xcan.feature.diagnostics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.DtcType
import com.pavloglez.xcan.core.model.FreezeFrameSnapshot
import com.pavloglez.xcan.core.model.ImReadinessStatus
import com.pavloglez.xcan.core.model.MonitorState
import com.pavloglez.xcan.core.model.ReadinessMonitor
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.LinkFooterStrip
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileHoldKey
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.rememberReducedMotion
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.LedRed
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.diagnostics.presentation.DiagnosticsIntent
import com.pavloglez.xcan.feature.diagnostics.presentation.DiagnosticsState
import com.pavloglez.xcan.feature.diagnostics.presentation.DiagnosticsViewModel
import com.pavloglez.xcan.feature.diagnostics.presentation.ScanStatus
import com.pavloglez.xcan.feature.diagnostics.ui.DtcScanningContent
import java.util.Locale

@Composable
fun DiagnosticsRoute(
    onOpenCanBus: () -> Unit = {},
    viewModel: DiagnosticsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DiagnosticsScreen(
        state = state,
        onScanClicked = { viewModel.onIntent(DiagnosticsIntent.ScanFaultCodes) },
        onClearClicked = { viewModel.onIntent(DiagnosticsIntent.ClearFaultCodes) },
        onReadFreezeFrame = { viewModel.onIntent(DiagnosticsIntent.ReadFreezeFrame) },
        onToggleHoldScan = { viewModel.onIntent(DiagnosticsIntent.ToggleHoldScan) },
        onAbortScan = { viewModel.onIntent(DiagnosticsIntent.AbortScan) },
        onOpenCanBus = onOpenCanBus
    )
}

@Composable
fun DiagnosticsScreen(
    state: DiagnosticsState,
    onScanClicked: () -> Unit,
    onClearClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onReadFreezeFrame: () -> Unit = {},
    onToggleHoldScan: () -> Unit = {},
    onAbortScan: () -> Unit = {},
    onOpenCanBus: () -> Unit = {}
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val reducedMotion = rememberReducedMotion()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChassisSurface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    horizontal = XCanTokens.ScreenMargin,
                    vertical = XCanTokens.SpaceMd
                ),
            verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            if (state.scanStatus == ScanStatus.SCANNING) {
                DtcScanningContent(
                    state = state,
                    onToggleHold = onToggleHoldScan,
                    onAbortScan = onAbortScan
                )
            } else {
                // 1. OVERVIEW CHASSIS PANEL
                DtcOverviewPanel(state = state)

                // 2. TACTILE HARDWARE CONTROL BAR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
                ) {
                    TactileKey(
                        label = "Scan for Faults",
                        indexTag = "[01] READ",
                        subLabel = if (state.scanStatus == ScanStatus.SUCCESS) "RE-SCAN" else "MODE 03/07/0A",
                        icon = Icons.Filled.Refresh,
                        variant = TactileKeyVariant.CHALK,
                        enabled = state.isConnected && state.scanStatus != ScanStatus.CLEARING,
                        testTag = "btn_scan_dtcs",
                        onClick = onScanClicked,
                        modifier = Modifier.weight(1.2f)
                    )
                    TactileKey(
                        label = "CLEAR ALL",
                        indexTag = "[!] HAZARD",
                        subLabel = "MODE 04",
                        icon = Icons.Filled.DeleteForever,
                        variant = TactileKeyVariant.VERMILION,
                        enabled = state.isConnected && state.faultCodes.isNotEmpty() && state.scanStatus != ScanStatus.CLEARING,
                        testTag = "btn_clear_dtcs",
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.weight(1f)
                    )
                    TactileKey(
                        label = "FRAME",
                        indexTag = "[02] SNAP",
                        subLabel = "MODE 02",
                        icon = Icons.Filled.CameraAlt,
                        enabled = state.isConnected,
                        testTag = "btn_read_freeze_frame",
                        onClick = onReadFreezeFrame,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                // 3. INLINE CHALK CONFIRMATION PLATE WITH HOLD-TO-ERASE SAFEGUARD
                AnimatedVisibility(
                    visible = showClearConfirm,
                    enter = if (reducedMotion) fadeIn() else expandVertically(XCanSprings.defaultUi()) + fadeIn(XCanSprings.defaultUi()),
                    exit = if (reducedMotion) fadeOut() else shrinkVertically(XCanSprings.defaultUi()) + fadeOut()
                ) {
                    ChassisPanel(
                        inverted = true,
                        accentBorderColor = Vermilion,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModuleHeader(
                                indexTag = "[!]",
                                title = "CONFIRM ECU DTC ERASE",
                                inverted = true
                            )
                            Text(
                                text = "Clears stored/pending trouble codes, turns off MIL check-engine lamp, and resets OBD-II readiness drive-cycle monitors. Hold key to execute Mode 04.",
                                style = TelemetryType.BodySm,
                                color = ChassisLowest
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TactileKey(
                                    label = "CANCEL",
                                    onClick = { showClearConfirm = false },
                                    modifier = Modifier.weight(1f)
                                )
                                TactileHoldKey(
                                    label = "HOLD TO CLEAR",
                                    holdLabel = "ERASING...",
                                    variant = TactileKeyVariant.VERMILION,
                                    testTag = "btn_confirm_clear_dtcs",
                                    onHoldComplete = {
                                        showClearConfirm = false
                                        onClearClicked()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 4. DISCONNECTED / HEALTHY / ERROR / FAULT REGISTRY
                when {
                    !state.isConnected -> {
                        ChassisPanel(inverted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ModuleHeader(
                                    indexTag = "[LINK DOWN]",
                                    title = "ADAPTER NOT CONNECTED",
                                    inverted = true
                                )
                                Text(
                                    text = "Please connect to the OBD2 adapter to run a scan.",
                                    style = TelemetryType.BodyMd,
                                    color = ChassisLowest
                                )
                            }
                        }
                    }
                    state.scanStatus == ScanStatus.ERROR -> {
                        ChassisPanel(accentBorderColor = LedRed, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ModuleHeader(
                                    indexTag = "[ERR]",
                                    title = "BUS COMMUNICATION FAULT",
                                    trailingText = "RETRY"
                                )
                                Text(
                                    text = "ECU interrogation timed out or returned BUS ERROR. Verify ignition is ON.",
                                    style = TelemetryType.BodySm,
                                    color = Chalk
                                )
                            }
                        }
                    }
                    state.scanStatus == ScanStatus.SUCCESS && state.faultCodes.isEmpty() -> {
                        ChassisPanel(accentBorderColor = RacingGreen, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ModuleHeader(
                                    indexTag = "[OK]",
                                    title = "ZERO FAULTS REGISTERED",
                                    trailingText = "VERIFIED",
                                    trailingColor = RacingGreen
                                )
                                Text(
                                    text = "No fault codes detected. Your vehicle is healthy!",
                                    style = TelemetryType.BodyMd,
                                    color = Chalk
                                )
                            }
                        }
                    }
                }

                if (state.faultCodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = String.format(Locale.US, "RECORDED FAULT REGISTRY [%02d]", state.faultCodes.size),
                            style = TelemetryType.LabelMd,
                            color = Chalk
                        )
                        Text(
                            text = "SORT: SEVERITY",
                            style = TelemetryType.LabelSm,
                            color = SubGridText
                        )
                    }

                    state.faultCodes.forEachIndexed { idx, dtc ->
                        val attachSnapshot = state.freezeFrame?.takeIf {
                            it.triggerDtc == dtc.code || (idx == 0 && it.hasAnyTelemetry)
                        }
                        FaultCodeChassisCard(
                            index = idx + 1,
                            dtc = dtc,
                            freezeFrame = attachSnapshot
                        )
                    }
                } else if (state.freezeFrame != null && state.freezeFrame.hasAnyTelemetry) {
                    FreezeFrameRibbon(snapshot = state.freezeFrame)
                }

                // 5. OBD-II I/M READINESS MONITORS MATRIX (Mode 0101)
                ImReadinessMatrixPanel(readiness = state.readiness)

                // 6. LAUNCH RAW CAN BUS SCANNER
                TactileKey(
                    label = "OPEN CAN BUS NETWORK SCANNER",
                    indexTag = "[ISO 11898]",
                    subLabel = "PHYSICAL ECU TOPOLOGY & HEX SNIFFER",
                    icon = Icons.Filled.Radar,
                    testTag = "btn_open_can_bus",
                    onClick = onOpenCanBus,
                    modifier = Modifier.fillMaxWidth()
                )

                LinkFooterStrip(
                    isConnected = state.isConnected,
                    protocolLabel = state.protocolName,
                    supplyVoltage = state.batteryVoltage,
                    latencyMs = state.latencyMs
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DtcOverviewPanel(state: DiagnosticsState) {
    val headerStatus = when (state.scanStatus) {
        ScanStatus.SUCCESS -> "[ DTC SCAN COMPLETED ]"
        ScanStatus.CLEARING -> "[ ERASING ECU MEMORY... ]"
        ScanStatus.ERROR -> "[ SCAN ERROR ]"
        else -> "[ DIAGNOSTIC STANDBY ]"
    }

    ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headerStatus,
                    style = TelemetryType.LabelMd,
                    color = if (state.faultCodes.isNotEmpty()) Vermilion else Chalk
                )
                Text(
                    text = state.activeVehicleName.uppercase(),
                    style = TelemetryType.LabelSm,
                    color = SubGridText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = if (state.faultCodes.isEmpty()) "FAULT COUNTER" else "ACTIVE FAULTS DETECTED",
                        style = TelemetryType.LabelSm,
                        color = SubGridText
                    )
                    Text(
                        text = String.format(Locale.US, "%02d REGISTERED", state.faultCodes.size),
                        style = TelemetryType.HeadlineLg,
                        color = if (state.faultCodes.isNotEmpty()) Vermilion else Chalk
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("ECU ADDR: 0x7E0", style = TelemetryType.LabelSm, color = SubGridText)
                    Text("PROTO: ${state.protocolName}", style = TelemetryType.LabelSm, color = Chalk)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricCountCell(
                    label = "MIL LAMP",
                    value = if (state.isMilOn) "ACTIVE" else "OFF",
                    valueColor = if (state.isMilOn) Vermilion else RacingGreen,
                    modifier = Modifier.weight(1.2f)
                )
                MetricCountCell(
                    label = "STORED CODES",
                    value = String.format(Locale.US, "%02d", state.storedCodes.size),
                    valueColor = if (state.storedCodes.isNotEmpty()) Vermilion else Chalk,
                    modifier = Modifier.weight(1f)
                )
                MetricCountCell(
                    label = "PENDING CODES",
                    value = String.format(Locale.US, "%02d", state.pendingCodes.size),
                    valueColor = if (state.pendingCodes.isNotEmpty()) Amber else Chalk,
                    modifier = Modifier.weight(1f)
                )
                MetricCountCell(
                    label = "PERM CODES",
                    value = String.format(Locale.US, "%02d", state.permanentCodes.size),
                    valueColor = Chalk,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricCountCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(ChassisLowest)
            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Text(label, style = TelemetryType.LabelSm, color = SubGridText, maxLines = 1)
        Text(value, style = TelemetryType.LabelLg, color = valueColor, maxLines = 1)
    }
}

@Composable
private fun FaultCodeChassisCard(
    index: Int,
    dtc: DiagnosticTroubleCode,
    freezeFrame: FreezeFrameSnapshot?
) {
    val (tierLabel, tierColor) = when (dtc.type) {
        DtcType.STORED -> "STORED" to Vermilion
        DtcType.PENDING -> "PENDING" to Amber
        DtcType.PERMANENT -> "PERMANENT" to LedRed
    }
    val formattedSubsystem = dtc.subsystem
        .replace(" // ", " · ")
        .replace("//", "")
        .trim()

    ChassisPanel(
        accentBorderColor = tierColor.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(tierColor)
                    )
                    Text(
                        text = "DTC #$index · ${dtc.type.name}",
                        style = TelemetryType.LabelSm,
                        color = tierColor
                    )
                }
                Text(
                    text = "[ $formattedSubsystem ]",
                    style = TelemetryType.LabelSm,
                    color = SubGridText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dtc.code,
                    style = TelemetryType.HeadlineXlMobile,
                    color = Chalk
                )
                StatusPill(
                    label = tierLabel,
                    accentColor = tierColor,
                    textColor = tierColor
                )
            }

            Text(
                text = dtc.description ?: "Diagnostic Trouble Code ${dtc.code}",
                style = TelemetryType.BodyMd,
                color = Chalk
            )

            if (freezeFrame != null && freezeFrame.hasAnyTelemetry) {
                FreezeFrameRibbon(snapshot = freezeFrame)
            }
        }
    }
}

@Composable
private fun FreezeFrameRibbon(snapshot: FreezeFrameSnapshot) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(ChassisLowest)
            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("TRIGGER SNAPSHOT DATA (MODE 02)", style = TelemetryType.LabelSm, color = SubGridText)
            Text(
                text = snapshot.triggerDtc?.let { "TRIG: $it" } ?: "FRAME 0x00",
                style = TelemetryType.LabelSm,
                color = Vermilion
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FreezeMetric("RPM", snapshot.rpm?.let { "${it.toInt()}" } ?: "--")
            FreezeMetric("SPEED", snapshot.speedKmh?.let { "${it.toInt()} KM/H" } ?: "--")
            FreezeMetric(
                "STFT B1",
                snapshot.shortTermFuelTrimPercent?.let {
                    String.format(Locale.US, "%+.1f%%", it)
                } ?: "--"
            )
            FreezeMetric("ECT", snapshot.coolantCelsius?.let { "${it.toInt()}°C" } ?: "--")
        }
    }
}

@Composable
private fun FreezeMetric(label: String, value: String) {
    Column {
        Text(label, style = TelemetryType.LabelSm, color = SubGridText)
        Text(value, style = TelemetryType.LabelMd, color = Chalk)
    }
}

@Composable
private fun ImReadinessMatrixPanel(readiness: ImReadinessStatus?) {
    val monitors = readiness?.supportedMonitors?.ifEmpty { null } ?: listOf(
        ReadinessMonitor("MISFIRE", "MISFIRE", MonitorState.NOT_SUPPORTED),
        ReadinessMonitor("FUEL", "FUEL SYSTEM", MonitorState.NOT_SUPPORTED),
        ReadinessMonitor("COMP", "COMPONENTS", MonitorState.NOT_SUPPORTED),
        ReadinessMonitor("CAT", "CATALYST", MonitorState.NOT_SUPPORTED),
        ReadinessMonitor("EVAP", "EVAP SYSTEM", MonitorState.NOT_SUPPORTED),
        ReadinessMonitor("O2", "O2 SENSOR", MonitorState.NOT_SUPPORTED),
        ReadinessMonitor("EGR", "EGR SYSTEM", MonitorState.NOT_SUPPORTED)
    )
    val summaryText = if (readiness != null && readiness.supportedCount > 0) {
        "${readiness.readyCount}/${readiness.supportedCount} READY"
    } else {
        "SCAN FOR 0101"
    }

    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ModuleHeader(
                indexTag = "[I/M]",
                title = "OBD-II READINESS STATUS",
                trailingText = summaryText,
                trailingColor = if (readiness != null && readiness.readyCount == readiness.supportedCount) RacingGreen else Amber
            )

            monitors.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { mon ->
                        val (tag, col) = when (mon.state) {
                            MonitorState.READY -> "[ READY ]" to RacingGreen
                            MonitorState.INCOMPLETE -> "[ UNSET ]" to Amber
                            MonitorState.NOT_SUPPORTED -> "[ -- ]" to SubGridText
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                                .background(ChassisLowest)
                                .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mon.label, style = TelemetryType.LabelSm, color = Chalk, maxLines = 1)
                            Text(tag, style = TelemetryType.LabelSm, color = col, maxLines = 1)
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DiagnosticsScreenPreview() {
    XCanTheme {
        DiagnosticsScreen(
            state = DiagnosticsState(
                connectionStatus = ConnectionStatus.CONNECTED,
                scanStatus = ScanStatus.SUCCESS,
                activeVehicleName = "2018 Mazda 3 2.5L",
                batteryVoltage = 14.2f,
                latencyMs = 12L,
                faultCodes = listOf(
                    DiagnosticTroubleCode("P0171", "System Too Lean (Bank 1)", DtcType.STORED, "POWERTRAIN · FUEL & AIR"),
                    DiagnosticTroubleCode("P0420", "Catalyst System Efficiency Below Threshold (Bank 1)", DtcType.PENDING, "EMISSIONS · EXHAUST")
                ),
                freezeFrame = FreezeFrameSnapshot(
                    triggerDtc = "P0171",
                    rpm = 2140f,
                    speedKmh = 58f,
                    shortTermFuelTrimPercent = 24.2f,
                    coolantCelsius = 88f
                )
            ),
            onScanClicked = {},
            onClearClicked = {}
        )
    }
}
