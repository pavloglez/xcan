package com.pavloglez.xcan.feature.canbus.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.CanIdSummary
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.MonitorMode
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.SegmentedMeter
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.bounceClick
import com.pavloglez.xcan.core.ui.components.rememberReducedMotion
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.LedRed
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.canbus.presentation.CanBusIntent
import com.pavloglez.xcan.feature.canbus.presentation.CanBusUiState
import com.pavloglez.xcan.feature.canbus.presentation.DiscoveryStatus
import java.util.Locale

@Composable
fun CanScanAndMonitorContent(
    state: CanBusUiState,
    showTopology: Boolean,
    onIntent: (CanBusIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFilterDrawer by remember { mutableStateOf(false) }
    var filterIdInput by remember(state.activeFilterIdHex) { mutableStateOf(state.activeFilterIdHex) }
    var filterMaskInput by remember(state.activeFilterMaskHex) { mutableStateOf(state.activeFilterMaskHex) }
    val reducedMotion = rememberReducedMotion()

    val isScanning = state.discoveryStatus is DiscoveryStatus.Scanning

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = XCanTokens.ScreenMargin,
            vertical = XCanTokens.SpaceMd
        ),
        verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
    ) {
        // 1. CAN BUS SYSTEM HEADER & BUS LOAD TELEMETRY STRIP
        item(key = "can_header") {
            ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleHeader(
                        indexTag = "[+]",
                        title = "CAN BUS INTERROGATION · ISO 11898",
                        trailingText = "${state.selectedBusProfile.baudRateKbps} KBPS",
                        trailingColor = if (state.isConnected) RacingGreen else SubGridText
                    )

                    // Bus profile selector pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CanBusProfile.entries.forEach { profile ->
                            val selected = profile == state.selectedBusProfile
                            Box(
                                modifier = Modifier
                                    .bounceClick(
                                        role = Role.RadioButton,
                                        onClick = { onIntent(CanBusIntent.SelectBusProfile(profile)) }
                                    )
                                    .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                                    .background(if (selected) Vermilion else ChassisHigh)
                                    .border(
                                        XCanTokens.BorderHairline,
                                        if (selected) Vermilion else GridGray,
                                        RoundedCornerShape(XCanTokens.CornerMicro)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.shortName,
                                    style = TelemetryType.LabelSm,
                                    color = if (selected) ChassisLowest else Chalk
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("BUS LOAD UTILIZATION", style = TelemetryType.LabelSm, color = SubGridText)
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f%% [PEAK: %.1f%%]",
                                state.monitorStats.busLoadPercent,
                                state.monitorStats.peakBusLoadPercent
                            ),
                            style = TelemetryType.LabelMd,
                            color = Chalk
                        )
                    }

                    SegmentedMeter(
                        fraction = state.monitorStats.busLoadPercent / 100f,
                        segments = 20,
                        segmentHeight = 12.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmallMetricBox(
                            label = "THROUGHPUT",
                            value = "${state.monitorStats.framesPerSecond.toInt()} FPS",
                            modifier = Modifier.weight(1f)
                        )
                        SmallMetricBox(
                            label = "OVERFLOWS",
                            value = String.format(Locale.US, "%02d", state.monitorStats.overflowCount),
                            accent = if (state.monitorStats.overflowCount > 0) Amber else Chalk,
                            modifier = Modifier.weight(1f)
                        )
                        SmallMetricBox(
                            label = "DROPPED",
                            value = "${state.monitorStats.droppedFrames}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. TACTILE TRIGGER CONTROLS ([01] FULL SCAN · [02] SNIFFER · [03] FILTER)
        item(key = "can_triggers") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TactileKey(
                        label = if (isScanning) "STOP SCAN" else "FULL SCAN",
                        indexTag = "[01] ACTIVE",
                        icon = Icons.Filled.Radar,
                        variant = if (isScanning) TactileKeyVariant.VERMILION else TactileKeyVariant.CHALK,
                        enabled = state.isConnected,
                        onClick = {
                            if (isScanning) onIntent(CanBusIntent.CancelDiscovery)
                            else onIntent(CanBusIntent.StartDiscovery)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TactileKey(
                        label = if (state.isMonitoring) "STOP SNIFF" else "SNIFFER",
                        indexTag = "[02] ARB-ID",
                        icon = if (state.isMonitoring) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        variant = if (state.isMonitoring) TactileKeyVariant.VERMILION else TactileKeyVariant.CHARCOAL,
                        isActive = state.isMonitoring,
                        enabled = state.isConnected,
                        onClick = {
                            if (state.isMonitoring) onIntent(CanBusIntent.StopMonitor)
                            else onIntent(CanBusIntent.StartMonitor)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TactileKey(
                        label = "FILTER",
                        indexTag = "[03] MASK",
                        icon = Icons.Filled.FilterAlt,
                        isActive = showFilterDrawer || state.activeFilterIdHex.isNotBlank(),
                        onClick = { showFilterDrawer = !showFilterDrawer },
                        modifier = Modifier.weight(0.9f)
                    )
                }

                AnimatedVisibility(
                    visible = showFilterDrawer,
                    enter = if (reducedMotion) fadeIn() else expandVertically(XCanSprings.defaultUi()) + fadeIn(XCanSprings.defaultUi()),
                    exit = if (reducedMotion) fadeOut() else shrinkVertically(XCanSprings.defaultUi()) + fadeOut()
                ) {
                    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModuleHeader(indexTag = "[MASK]", title = "HARDWARE ACCEPTANCE FILTER & MODE")
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MonitorMode.entries.forEach { mode ->
                                    val label = when (mode) {
                                        MonitorMode.RAW_SNIFF -> "RAW ATMA"
                                        MonitorMode.SHARDED_SWEEP -> "SHARDED"
                                        MonitorMode.GATEWAY_UDS_POLL -> "UDS POLL"
                                    }
                                    TactileKey(
                                        label = label,
                                        compact = true,
                                        isActive = state.monitorMode == mode,
                                        onClick = { onIntent(CanBusIntent.SelectMonitorMode(mode)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = filterIdInput,
                                    onValueChange = { filterIdInput = it.uppercase() },
                                    label = { Text("ARB ID (HEX)", style = TelemetryType.LabelSm) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = filterMaskInput,
                                    onValueChange = { filterMaskInput = it.uppercase() },
                                    label = { Text("MASK (HEX)", style = TelemetryType.LabelSm) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TactileKey(
                                    label = "APPLY FILTER",
                                    variant = TactileKeyVariant.VERMILION,
                                    compact = true,
                                    onClick = {
                                        onIntent(CanBusIntent.UpdateHardwareFilter(filterIdInput, filterMaskInput))
                                        showFilterDrawer = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                TactileKey(
                                    label = "DEEP SWEEP: ${if (state.deepSweepEnabled) "ON" else "OFF"}",
                                    compact = true,
                                    isActive = state.deepSweepEnabled,
                                    onClick = { onIntent(CanBusIntent.ToggleDeepSweep(!state.deepSweepEnabled)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gateway / Warning Banner (preserves CanBusScreenTest contract)
        if (state.monitorBannerMessage != null || state.gatewayStatus == GatewayStatus.FILTERED_GATEWAY) {
            item(key = "gateway_banner") {
                ChassisPanel(
                    accentBorderColor = Amber,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monitor_warning_banner")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModuleHeader(
                            indexTag = "[GATEWAY]",
                            title = "FILTERED DIAGNOSTIC GATEWAY",
                            trailingText = "ATTN",
                            trailingColor = Amber
                        )
                        Text(
                            text = state.monitorBannerMessage ?: "Passive broadcast blocked by gateway.",
                            style = TelemetryType.BodySm,
                            color = Chalk
                        )
                        if (state.gatewayStatus == GatewayStatus.FILTERED_GATEWAY) {
                            TactileKey(
                                label = "Switch to Active UDS DID Poll",
                                variant = TactileKeyVariant.AMBER,
                                compact = true,
                                onClick = { onIntent(CanBusIntent.SwitchToGatewayUdsMode) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Discovery Error or Progress Banner
        when (val ds = state.discoveryStatus) {
            is DiscoveryStatus.Scanning -> {
                item(key = "disc_progress") {
                    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModuleHeader(
                                indexTag = "[SWEEP]",
                                title = "PROBING 0x${ds.currentIdHex}",
                                trailingText = "${ds.checked}/${ds.total}"
                            )
                            SegmentedMeter(
                                fraction = ds.checked.toFloat() / ds.total.coerceAtLeast(1).toFloat(),
                                segments = 16,
                                segmentHeight = 10.dp
                            )
                        }
                    }
                }
            }
            is DiscoveryStatus.Error -> {
                item(key = "disc_error") {
                    ChassisPanel(accentBorderColor = LedRed, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ModuleHeader(indexTag = "[ERR]", title = "DISCOVERY FAULT", trailingColor = LedRed)
                            Text(text = ds.message, style = TelemetryType.BodySm, color = Chalk)
                        }
                    }
                }
            }
            else -> Unit
        }

        // 3. DETECTED PHYSICAL CAN BUS NODES (ECU MATRIX)
        if (showTopology) {
            item(key = "topology_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("[+] BUS TOPOLOGY · PHYSICAL NODES", style = TelemetryType.LabelMd, color = Chalk)
                    Text("${state.discoveredEcus.size} DISCOVERED", style = TelemetryType.LabelSm, color = Vermilion)
                }
            }

            if (state.discoveredEcus.isEmpty()) {
                item(key = "no_ecus") {
                    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "NO PHYSICAL ECUS MAPPED YET. PRESS [01 FULL SCAN] TO INTERROGATE 0x700..0x7FF.",
                            style = TelemetryType.BodySm,
                            color = SubGridText
                        )
                    }
                }
            } else {
                items(state.discoveredEcus, key = { "${it.requestId}_${it.responseId}" }) { ecu ->
                    EcuTopologyCard(ecu = ecu)
                }
            }
        }

        // 4. LIVE ARBITRATION ID PACKET SNIFFER MATRIX (HEX TERMINAL)
        item(key = "sniffer_matrix") {
            ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModuleHeader(
                        indexTag = "[MONITOR]",
                        title = "CAN FRAME SNIFFER",
                        trailingText = "IDS: ${state.liveIdTable.size} · ${state.monitorStats.activeFilterLabel}"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ChassisLowest)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text("ARB_ID", style = TelemetryType.LabelSm, color = SubGridText, modifier = Modifier.width(62.dp))
                        Text("DLC", style = TelemetryType.LabelSm, color = SubGridText, modifier = Modifier.width(32.dp))
                        Text("DATA [HEX PAYLOAD]", style = TelemetryType.LabelSm, color = SubGridText, modifier = Modifier.weight(1f))
                        Text("CYCLE", style = TelemetryType.LabelSm, color = SubGridText)
                    }

                    if (state.liveIdTable.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ChassisLowest)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (state.isMonitoring) "LISTENING FOR CAN FRAMES..." else "SNIFFER STANDBY. PRESS [02 SNIFFER] TO STREAM.",
                                style = TelemetryType.BodySm,
                                color = SubGridText
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                                .background(ChassisLowest)
                                .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.liveIdTable.take(25).forEach { row ->
                                CanSnifferRow(summary = row)
                            }
                        }
                    }
                }
            }
        }

        // 5. ACTION TRIGGER FOOTER & TRUTHFUL SUPPLY VOLTAGE / ERROR DIAGNOSTICS
        item(key = "can_footer") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TactileKey(
                        label = if (state.isRecording) "STOP CAPTURE" else "RECORD LOG",
                        icon = Icons.Filled.FiberManualRecord,
                        variant = if (state.isRecording) TactileKeyVariant.VERMILION else TactileKeyVariant.CHARCOAL,
                        enabled = state.isConnected,
                        onClick = { onIntent(CanBusIntent.ToggleRecording) },
                        modifier = Modifier.weight(1f)
                    )
                    TactileKey(
                        label = if (state.isMonitoring) "PAUSE SNIFFER" else "CLEAR TABLE",
                        icon = Icons.Filled.Pause,
                        onClick = {
                            if (state.isMonitoring) onIntent(CanBusIntent.StopMonitor)
                            else onIntent(CanBusIntent.ClearMonitorTable)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ModuleHeader(
                            title = "ADAPTER TRANSCEIVER & SUPPLY DIAGNOSTICS",
                            trailingText = if (state.monitorStats.overflowCount == 0) "NOMINAL" else "OVERFLOW",
                            trailingColor = if (state.monitorStats.overflowCount == 0) RacingGreen else Amber
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.supplyVoltage?.let { String.format(Locale.US, "PIN-16 BATT: %.2fV", it) } ?: "PIN-16 BATT: --.-V",
                                style = TelemetryType.LabelSm,
                                color = Chalk
                            )
                            Text(
                                text = "FRAMES: ${state.monitorStats.totalFrames}",
                                style = TelemetryType.LabelSm,
                                color = Chalk
                            )
                            Text(
                                text = "GW: ${state.gatewayStatus.name}",
                                style = TelemetryType.LabelSm,
                                color = SubGridText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EcuTopologyCard(ecu: EcuNode) {
    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        label = "0x${ecu.requestIdHex()}",
                        accentColor = Vermilion,
                        textColor = Vermilion
                    )
                    Text(
                        text = ecu.name ?: "ECU 0x${ecu.responseIdHex()}",
                        style = TelemetryType.LabelLg,
                        color = Chalk
                    )
                }
                StatusPill(
                    label = "${ecu.dtcCount} DTCs",
                    accentColor = if (ecu.dtcCount > 0) Amber else RacingGreen,
                    textColor = if (ecu.dtcCount > 0) Amber else RacingGreen
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("RX: 0x${ecu.responseIdHex()}", style = TelemetryType.LabelSm, color = SubGridText)
                Text("BUS: ${ecu.busProfile.shortName}", style = TelemetryType.LabelSm, color = SubGridText)
                ecu.partNumber?.let {
                    Text("PN: $it", style = TelemetryType.LabelSm, color = Chalk)
                }
            }

            ecu.vin?.let { vin ->
                Text(
                    text = "VIN: $vin",
                    style = TelemetryType.BodySm,
                    color = Chalk
                )
            }
        }
    }
}

@Composable
private fun CanSnifferRow(summary: CanIdSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "0x${summary.idHex()}",
            style = TelemetryType.LabelMd,
            color = Vermilion,
            modifier = Modifier.width(62.dp)
        )
        Text(
            text = "${summary.lastData.size}",
            style = TelemetryType.BodySm,
            color = SubGridText,
            modifier = Modifier.width(32.dp)
        )
        Text(
            text = summary.dataHex(),
            style = TelemetryType.BodySm,
            color = Chalk,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = summary.cycleTimeMs()?.let { "${it}ms" } ?: "--",
            style = TelemetryType.LabelSm,
            color = SubGridText
        )
    }
}

@Composable
private fun SmallMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color = Chalk
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(ChassisLowest)
            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
            .padding(6.dp)
    ) {
        Text(label, style = TelemetryType.LabelSm, color = SubGridText)
        Text(value, style = TelemetryType.LabelLg, color = accent)
    }
}
