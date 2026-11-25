package com.pavloglez.xcan.feature.canbus.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.data.CanExportFormat
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.TxDecision
import com.pavloglez.xcan.core.model.UdsResponse
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.LedRed
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.canbus.presentation.CanBusIntent
import com.pavloglez.xcan.feature.canbus.presentation.CanBusUiState

@Composable
fun CanTxConsoleContent(
    state: CanBusUiState,
    onIntent: (CanBusIntent) -> Unit,
    onRequestArmDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speed = state.lastVerifiedSpeedKph
    val speedColor = when {
        speed == null -> Amber
        speed == 0f -> RacingGreen
        else -> LedRed
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = XCanTokens.ScreenMargin,
            vertical = XCanTokens.SpaceMd
        ),
        verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
    ) {
        // 1. SAFETY INTERLOCK CHASSIS
        item(key = "tx_safety") {
            ChassisPanel(
                accentBorderColor = if (state.isArmed) Amber else RacingGreen,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.isArmed) "TX ARMED (Active)" else "TX DISARMED (Safe)",
                                style = TelemetryType.HeadlineMd,
                                color = if (state.isArmed) Amber else RacingGreen,
                                modifier = Modifier.semantics { testTag = "tx_arm_status" }
                            )
                            Text(
                                text = "Flashing (0x34–0x37) & 0x28 hard-blocked · 50 fps cap",
                                style = TelemetryType.LabelSm,
                                color = SubGridText
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TactileKey(
                            label = if (state.isArmed) "DISARM" else "ARM TX",
                            icon = if (state.isArmed) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            variant = if (state.isArmed) TactileKeyVariant.VERMILION else TactileKeyVariant.AMBER,
                            compact = true,
                            onClick = {
                                if (state.isArmed) onIntent(CanBusIntent.DisarmTransmitter)
                                else onRequestArmDialog()
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                speed == null -> "Speed interlock: unverified (010D)"
                                speed == 0f -> "Speed interlock: 0 km/h (Standstill OK)"
                                else -> "Speed interlock: ${speed.toInt()} km/h (TX BLOCKED)"
                            },
                            style = TelemetryType.BodySm,
                            color = speedColor
                        )
                        TextButton(onClick = { onIntent(CanBusIntent.RefreshVehicleSpeed) }) {
                            Text("CHECK 010D", style = TelemetryType.LabelSm, color = Vermilion)
                        }
                    }
                }
            }
        }

        // 2. FRAME COMPOSER TERMINAL
        item(key = "tx_composer") {
            ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleHeader(indexTag = "[TX]", title = "UDS / RAW FRAME COMPOSER")

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TactileKey(
                            label = "UDS ISO-TP",
                            compact = true,
                            isActive = !state.txRawMode,
                            onClick = {
                                onIntent(CanBusIntent.UpdateTxFields(state.txTargetIdHex, state.txResponseIdHex, state.txServiceIdHex, state.txPayloadHex, false))
                            }
                        )
                        TactileKey(
                            label = "RAW CAN",
                            compact = true,
                            isActive = state.txRawMode,
                            onClick = {
                                onIntent(CanBusIntent.UpdateTxFields(state.txTargetIdHex, state.txResponseIdHex, state.txServiceIdHex, state.txPayloadHex, true))
                            }
                        )
                        TactileKey(
                            label = "VIN F190",
                            compact = true,
                            onClick = { onIntent(CanBusIntent.ApplyUdsPreset("22", "F190")) }
                        )
                        TactileKey(
                            label = "TESTER 3E",
                            compact = true,
                            onClick = { onIntent(CanBusIntent.ApplyUdsPreset("3E", "00")) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.txTargetIdHex,
                            onValueChange = {
                                onIntent(CanBusIntent.UpdateTxFields(it, state.txResponseIdHex, state.txServiceIdHex, state.txPayloadHex, state.txRawMode))
                            },
                            label = { Text("TX ID (HEX)", style = TelemetryType.LabelSm) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (!state.txRawMode) {
                            OutlinedTextField(
                                value = state.txResponseIdHex,
                                onValueChange = {
                                    onIntent(CanBusIntent.UpdateTxFields(state.txTargetIdHex, it, state.txServiceIdHex, state.txPayloadHex, false))
                                },
                                label = { Text("RX ID (HEX)", style = TelemetryType.LabelSm) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!state.txRawMode) {
                            OutlinedTextField(
                                value = state.txServiceIdHex,
                                onValueChange = {
                                    onIntent(CanBusIntent.UpdateTxFields(state.txTargetIdHex, state.txResponseIdHex, it, state.txPayloadHex, false))
                                },
                                label = { Text("SID", style = TelemetryType.LabelSm) },
                                singleLine = true,
                                modifier = Modifier.weight(0.4f)
                            )
                        }
                        OutlinedTextField(
                            value = state.txPayloadHex,
                            onValueChange = {
                                onIntent(CanBusIntent.UpdateTxFields(state.txTargetIdHex, state.txResponseIdHex, state.txServiceIdHex, it, state.txRawMode))
                            },
                            label = { Text("PAYLOAD (HEX)", style = TelemetryType.LabelSm) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    TactileKey(
                        label = if (state.txInFlight) "TRANSMITTING..." else "TRANSMIT FRAME",
                        icon = Icons.AutoMirrored.Filled.Send,
                        variant = TactileKeyVariant.VERMILION,
                        enabled = state.isConnected && !state.txInFlight,
                        onClick = { onIntent(CanBusIntent.SendTx) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    state.lastTxResult?.let { res ->
                        val (label, color) = when (val d = res.decision) {
                            is TxDecision.Denied -> "DENIED: ${d.reason}" to LedRed
                            TxDecision.Allowed -> when (val u = res.udsResponse) {
                                is UdsResponse.Positive -> {
                                    val hex = u.payload.joinToString(" ") { (it.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0') }
                                    "UDS OK (0x${(u.serviceId + 0x40).toString(16).uppercase()}): $hex" to RacingGreen
                                }
                                is UdsResponse.Negative -> "UDS NRC 0x${u.nrc.toString(16).uppercase()}: ${u.nrcName}" to Amber
                                is UdsResponse.Error -> "UDS ERROR: ${u.message}" to LedRed
                                null -> "RAW RX: ${res.rawResponseLines.joinToString(" | ")}" to Chalk
                            }
                        }
                        Text(text = label, style = TelemetryType.BodySm, color = color)
                    }
                }
            }
        }

        if (state.txAuditLogs.isNotEmpty()) {
            item(key = "audit_title") {
                Text("IMMUTABLE TX AUDIT LOG", style = TelemetryType.LabelMd, color = SubGridText)
            }
            items(state.txAuditLogs.take(20), key = { "${it.id}_${it.timestampMs}" }) { audit ->
                val accent = if (audit.allowed) RacingGreen else LedRed
                ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "0x${EcuNode.formatCanId(audit.targetId, audit.isExtended)} ${audit.payloadHex}",
                                style = TelemetryType.LabelMd,
                                color = Chalk
                            )
                            Text(
                                text = audit.denialReason ?: audit.responseSummary.orEmpty(),
                                style = TelemetryType.BodySm,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (audit.allowed) "[SENT]" else "[DENIED]",
                            style = TelemetryType.LabelSm,
                            color = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CanCapturesContent(
    state: CanBusUiState,
    onIntent: (CanBusIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = XCanTokens.ScreenMargin,
            vertical = XCanTokens.SpaceMd
        ),
        verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
    ) {
        if (state.savedSessions.isEmpty()) {
            item(key = "captures_empty") {
                ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ModuleHeader(indexTag = "[00]", title = "NO SAVED CAN CAPTURES")
                        Text(
                            text = "Trigger [RECORD LOG] in the Scan/Monitor console to capture encrypted CAN frames for candump (.log) or CSV export.",
                            style = TelemetryType.BodySm,
                            color = SubGridText
                        )
                    }
                }
            }
        } else {
            items(state.savedSessions, key = { it.id }) { session ->
                ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(session.name.uppercase(), style = TelemetryType.HeadlineMd, color = Chalk)
                                Text(
                                    text = "${session.busProfile.shortName} // ${session.frameCount} FRAMES // ${session.uniqueIdCount} IDS",
                                    style = TelemetryType.LabelSm,
                                    color = SubGridText
                                )
                            }
                            TactileKey(
                                label = "DEL",
                                icon = Icons.Filled.Delete,
                                compact = true,
                                onClick = { onIntent(CanBusIntent.DeleteSession(session.id)) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TactileKey(
                                label = "CANDUMP (.LOG)",
                                icon = Icons.Filled.FileDownload,
                                compact = true,
                                onClick = { onIntent(CanBusIntent.RequestExport(session.id, CanExportFormat.CANDUMP)) },
                                modifier = Modifier.weight(1f)
                            )
                            TactileKey(
                                label = "EXPORT CSV",
                                icon = Icons.Filled.FileDownload,
                                variant = TactileKeyVariant.VERMILION,
                                compact = true,
                                onClick = { onIntent(CanBusIntent.RequestExport(session.id, CanExportFormat.CSV)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}
