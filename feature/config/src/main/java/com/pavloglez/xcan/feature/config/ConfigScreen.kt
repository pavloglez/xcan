package com.pavloglez.xcan.feature.config

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pavloglez.xcan.core.ui.R
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.bounceClick
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.config.presentation.ConfigIntent
import com.pavloglez.xcan.feature.config.presentation.ConfigState
import com.pavloglez.xcan.feature.config.presentation.ConfigViewModel
import java.util.Locale

@Composable
fun ConfigRoute(
    onOpenMaintenance: () -> Unit = {},
    onOpenCanBus: () -> Unit = {},
    viewModel: ConfigViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ConfigScreen(
        state = state,
        onToggleMetric = { viewModel.onIntent(ConfigIntent.ToggleMetric(it)) },
        onSelectProtocol = { viewModel.onIntent(ConfigIntent.SetProtocol(it)) },
        onOpenMaintenance = onOpenMaintenance,
        onOpenCanBus = onOpenCanBus
    )
}

@Composable
fun ConfigScreen(
    state: ConfigState,
    onToggleMetric: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onSelectProtocol: (String) -> Unit = {},
    onOpenMaintenance: () -> Unit = {},
    onOpenCanBus: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    val protocols = listOf(
        "AUTO" to "AUTO (ATSP0)",
        "HS_CAN_11_500" to "11B / 500K",
        "HS_CAN_29_500" to "29B / 500K",
        "HS_CAN_11_250" to "11B / 250K"
    )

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
            // 1. ECU CONFIGURATION HEADER & METRIC ROCKER
            ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.title_ecu_configuration),
                        style = TelemetryType.HeadlineLg,
                        color = Chalk
                    )
                    ModuleHeader(
                        indexTag = "[01]",
                        title = "MEASUREMENT TELEMETRY SCALE",
                        trailingText = if (state.useMetric) "ISO METRIC" else "US IMPERIAL",
                        trailingColor = Vermilion
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(onClick = { onToggleMetric(!state.useMetric) })
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.pref_use_metric_title),
                                style = TelemetryType.HeadlineMd,
                                color = Chalk
                            )
                            Text(
                                text = stringResource(R.string.pref_use_metric_summary),
                                style = TelemetryType.BodySm,
                                color = SubGridText
                            )
                        }
                        Switch(
                            checked = state.useMetric,
                            onCheckedChange = onToggleMetric,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ChassisLowest,
                                checkedTrackColor = Vermilion,
                                uncheckedThumbColor = Chalk,
                                uncheckedTrackColor = ChassisHigh,
                                uncheckedBorderColor = GridGray
                            )
                        )
                    }
                }
            }

            // 2. OBD-II / CAN PROTOCOL OVERRIDE SELECTOR
            ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleHeader(
                        indexTag = "[02]",
                        title = "ISO 15765-4 PROTOCOL SELECT",
                        trailingText = state.overrideProtocol
                    )
                    protocols.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (code, label) ->
                                TactileKey(
                                    label = label,
                                    compact = true,
                                    isActive = state.overrideProtocol == code,
                                    onClick = { onSelectProtocol(code) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 3. HARDWARE TRANSCEIVER FINGERPRINT
            ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                val caps = state.adapterCapabilities
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModuleHeader(
                        indexTag = "[03]",
                        title = "BLE TRANSCEIVER TELEMETRY",
                        trailingText = caps?.chipset?.name ?: "OFFLINE",
                        trailingColor = if (caps != null) RacingGreen else SubGridText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusPill(label = "FW", value = caps?.stnVersion ?: caps?.elmVersion?.ifBlank { "--" } ?: "--")
                        StatusPill(
                            label = "BATT",
                            value = state.linkMetrics.supplyVoltage?.let { String.format(Locale.US, "%.1fV", it) } ?: "--.-V"
                        )
                        StatusPill(
                            label = "RTT",
                            value = state.linkMetrics.latencyMs?.let { "${it}MS" } ?: "--"
                        )
                    }
                }
            }

            // 4. ENTHUSIAST SUB-CONSOLES (Maintenance & Raw CAN Bus)
            ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleHeader(
                        indexTag = "[04]",
                        title = "VEHICLE SERVICE & BUS TOOLS"
                    )
                    TactileKey(
                        label = "SERVICE & ODOMETER REGISTRY",
                        indexTag = "[MOD_A]",
                        subLabel = "INTERVAL SCHEDULES • LIVE PID 01A6 ODOMETER",
                        icon = Icons.Filled.Build,
                        variant = TactileKeyVariant.CHALK,
                        testTag = "btn_open_maintenance",
                        onClick = onOpenMaintenance,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TactileKey(
                        label = "CAN BUS TOPOLOGY & UDS CONSOLE",
                        indexTag = "[MOD_B]",
                        subLabel = "NODE DISCOVERY • HEX SNIFFER • ISO-TP TX",
                        icon = Icons.Filled.Radar,
                        variant = TactileKeyVariant.CHARCOAL,
                        testTag = "btn_open_canbus_from_conf",
                        onClick = onOpenCanBus,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ConfigScreenPreview() {
    XCanTheme {
        ConfigScreen(
            state = ConfigState(useMetric = true),
            onToggleMetric = {}
        )
    }
}
