package com.pavloglez.xcan.feature.diagnostics.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.model.EcuScanUnitState
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.LinkFooterStrip
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.SegmentedMeter
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.diagnostics.presentation.DiagnosticsState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DtcScanningContent(
    state: DiagnosticsState,
    onToggleHold: () -> Unit,
    onAbortScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.scanProgress.isHeld) {
        val start = System.currentTimeMillis() - elapsedMs
        while (!state.scanProgress.isHeld) {
            elapsedMs = System.currentTimeMillis() - start
            delay(100L)
        }
    }

    val pct = state.scanProgress.overallPercent.coerceIn(10, 100)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
    ) {
        // 1. TOP SCAN STATUS CHASSIS PLATE
        ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = "Scanning…",
                        value = "[ IN PROGRESS ]",
                        dotColor = Vermilion,
                        pulsing = true,
                        accentColor = Vermilion
                    )
                    Text(
                        text = "[+] ${state.activeVehicleName.uppercase()}",
                        style = TelemetryType.LabelSm,
                        color = SubGridText
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("BUS INTERROGATION", style = TelemetryType.LabelMd, color = Chalk)
                    Text("$pct%", style = TelemetryType.LabelLg, color = Vermilion)
                }

                SegmentedMeter(
                    fraction = pct / 100f,
                    segments = 20,
                    segmentHeight = 14.dp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0x0000_INIT", style = TelemetryType.LabelSm, color = SubGridText)
                    Text("${state.scanProgress.pidsQueried} SERVICES QUERIED", style = TelemetryType.LabelSm, color = Chalk)
                    Text("0x07FF_EOB", style = TelemetryType.LabelSm, color = SubGridText)
                }

                // 2x2 Diagnostic Readout Matrix
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReadoutCell(
                        label = "PROTOCOL",
                        value = state.protocolName,
                        sub = "OBD-II DIAGNOSTIC",
                        modifier = Modifier.weight(1f)
                    )
                    ReadoutCell(
                        label = "ADDRESS MAPPING",
                        value = "0x7DF > 0x7E8",
                        sub = "BROADCAST + PHY",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReadoutCell(
                        label = "TIMING",
                        value = String.format(Locale.US, "%04.1fs ELAPSED", elapsedMs / 1000f),
                        sub = state.latencyMs?.let { "RTT: ${it}ms" } ?: "AWAITING ACK",
                        modifier = Modifier.weight(1f)
                    )
                    ReadoutCell(
                        label = "SUPPLY BIAS",
                        value = state.batteryVoltage?.let { String.format(Locale.US, "%.1f V", it) } ?: "--.- V",
                        sub = "PIN 16 BATT",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. ACTIVE MODULE INTERROGATION MATRIX
        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleHeader(
                    indexTag = "[SEC_02]",
                    title = "MODULE MATRIX",
                    trailingText = "${state.scanProgress.ecuUnits.size} UNITS"
                )
                state.scanProgress.ecuUnits.forEach { unit ->
                    val (badgeText, badgeColor) = when (unit.state) {
                        EcuScanUnitState.SCANNING -> "[ SCANNING ${unit.progressPercent}% ]" to Vermilion
                        EcuScanUnitState.VERIFIED_CLEAN -> "[ VERIFIED : NO FAULTS ]" to RacingGreen
                        EcuScanUnitState.FAULT_FLAGGED -> "[ ${unit.faultCount} FAULT(S) ]" to Amber
                        EcuScanUnitState.QUEUED -> "[ QUEUED... ]" to SubGridText
                        EcuScanUnitState.UNREACHABLE -> "[ NO REPLY ]" to SubGridText
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                            .background(ChassisLowest)
                            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${unit.indexLabel} ${unit.name}",
                                style = TelemetryType.LabelMd,
                                color = Chalk
                            )
                            Text(
                                text = unit.subtitle,
                                style = TelemetryType.LabelSm,
                                color = SubGridText
                            )
                        }
                        Text(
                            text = badgeText,
                            style = TelemetryType.LabelSm,
                            color = badgeColor
                        )
                    }
                }
            }
        }

        // 3. LIVE CAN-BUS DATA STREAM & HEX LOG TERMINAL
        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ModuleHeader(
                    indexTag = "[>]",
                    title = "CAN BUS RAW FEED",
                    trailingText = if (state.scanProgress.isHeld) "PAUSED" else "LIVE STREAM"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                        .background(ChassisLowest)
                        .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val lines = state.rawBusFeed.takeLast(6)
                    if (lines.isEmpty()) {
                        Text("TX 0x7DF  02 03 00 00 00 00 00 00  [READ STORED DTC]", style = TelemetryType.BodySm, color = Vermilion)
                        Text("TX 0x7DF  02 07 00 00 00 00 00 00  [READ PENDING DTC]", style = TelemetryType.BodySm, color = Chalk)
                        Text("TX 0x7DF  02 01 01 00 00 00 00 00  [I/M READINESS]", style = TelemetryType.BodySm, color = Chalk)
                    } else {
                        lines.forEach { raw ->
                            Text(
                                text = raw,
                                style = TelemetryType.BodySm,
                                color = if (raw.startsWith("TX")) Vermilion else Chalk
                            )
                        }
                    }
                }
            }
        }

        // 4. HARDWARE CONTROL TRIGGERS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            TactileKey(
                label = if (state.scanProgress.isHeld) "RESUME BUS" else "HOLD BUS",
                indexTag = "[01]",
                subLabel = "FREEZE STREAM",
                icon = if (state.scanProgress.isHeld) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                isActive = state.scanProgress.isHeld,
                onClick = onToggleHold,
                modifier = Modifier.weight(1f)
            )
            TactileKey(
                label = "ABORT SCAN",
                indexTag = "[02]",
                subLabel = "SYS RESET",
                icon = Icons.Filled.Close,
                variant = TactileKeyVariant.VERMILION,
                testTag = "btn_abort_scan",
                onClick = onAbortScan,
                modifier = Modifier.weight(1f)
            )
        }

        LinkFooterStrip(
            isConnected = state.isConnected,
            protocolLabel = state.protocolName,
            supplyVoltage = state.batteryVoltage,
            latencyMs = state.latencyMs
        )
    }
}

@Composable
private fun ReadoutCell(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(ChassisLowest)
            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = TelemetryType.LabelSm, color = SubGridText)
        Text(value.uppercase(), style = TelemetryType.LabelMd, color = Chalk, maxLines = 1)
        Text(sub.uppercase(), style = TelemetryType.LabelSm, color = SubGridText, maxLines = 1)
    }
}
