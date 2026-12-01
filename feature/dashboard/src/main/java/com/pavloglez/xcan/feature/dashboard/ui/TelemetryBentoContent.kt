package com.pavloglez.xcan.feature.dashboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.data.LoggingState
import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.GhostReadout
import com.pavloglez.xcan.core.ui.components.LinkFooterStrip
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.OscilloscopeTrace
import com.pavloglez.xcan.core.ui.components.SegmentedMeter
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.VerticalSegmentedLadder
import com.pavloglez.xcan.core.ui.components.WireframeSpeedDial
import com.pavloglez.xcan.core.ui.components.bounceClick
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.dashboard.presentation.DashboardUIState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun StandardTelemetryContent(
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
    onToggleFreezeFrame: () -> Unit,
    onRequestLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sensors = state.telemetry?.sensors.orEmpty()
    val rpm = sensors[ObdConstants.PID_ENGINE_RPM]
    val rawSpeedKmh = sensors[ObdConstants.PID_VEHICLE_SPEED] ?: state.geoFix?.speedKmh
    val displaySpeed = rawSpeedKmh?.let { if (state.useMetric) it else it * ObdConstants.KMH_TO_MPH }
    val speedUnit = if (state.useMetric) "KM/H" else "MPH"
    val maxSpeed = if (state.useMetric) ObdConstants.DEFAULT_MAX_SPEED_KMH else ObdConstants.DEFAULT_MAX_SPEED_MPH

    val load = sensors[ObdConstants.PID_ENGINE_LOAD]
    val rawEct = sensors[ObdConstants.PID_COOLANT_TEMP]
    val displayEct = rawEct?.let { formatTemp(it, state.useMetric) }
    val tempUnit = if (state.useMetric) "°C" else "°F"

    val rawIat = sensors[ObdConstants.PID_INTAKE_TEMP]
    val displayIat = rawIat?.let { formatTemp(it, state.useMetric) }
    val rawAmb = sensors[ObdConstants.PID_AMBIENT_TEMP]
    val mapKpa = sensors[ObdConstants.PID_INTAKE_MAP]
    val maf = sensors[ObdConstants.PID_MAF_FLOW]
    val equivLambda = sensors[ObdConstants.PID_EQUIV_RATIO]

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
    ) {
        // 1. TOP HARDWARE MODULE · VEHICLE META BAR
        VehicleMetaModule(
            state = state,
            onShowCarSelect = onShowCarSelect,
            onToggleTrackMode = onToggleTrackMode,
            onRequestLocation = onRequestLocation
        )

        // 2. ADAPTER LINK CHASSIS BAR (Connect / Disconnect / Sensor Matrix / Comm Log)
        AdapterConnectionModule(
            state = state,
            onConnect = onConnect,
            onDisconnect = onDisconnect,
            onShowConfig = onShowConfig,
            onShowLogs = onShowLogs
        )

        // 3. GAUGES BENTO · RETRO-FUTURISTIC TE-INSPIRED INSTRUMENTS
        // [01] ENGINE RPM · FULL WIDTH SAMPLER DISPLAY
        val peakRpm = state.sessionPeaks[ObdConstants.PID_ENGINE_RPM]
        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleHeader(
                    indexTag = "[01]",
                    title = "ENGINE RPM",
                    trailingText = "REDLINE: 6,500"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    GhostReadout(
                        valueText = rpm?.toInt()?.toString() ?: "--",
                        unitText = "RPM",
                        ghostPattern = "8888",
                        valueStyle = TelemetryType.HeadlineXl,
                        valueColor = if ((rpm ?: 0f) >= ObdConstants.DEFAULT_REDLINE_RPM) Vermilion else Chalk
                    )
                    Text(
                        text = peakRpm?.let { "PEAK: ${it.toInt()} [HOLD]" } ?: "PEAK: ---- [HOLD]",
                        style = TelemetryType.LabelSm,
                        color = if (peakRpm != null) Amber else SubGridText
                    )
                }
                SegmentedMeter(
                    fraction = (rpm ?: 0f) / 7500f,
                    segments = 16,
                    warningStartFraction = 0.65f,
                    dangerStartFraction = 0.85f,
                    semanticsLabel = "Engine RPM level"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("0K", "2K", "4K", "6K", "7.5K").forEach { tick ->
                        Text(text = tick, style = TelemetryType.LabelSm, color = SubGridText)
                    }
                }
            }
        }

        // ROW: [02] VEHICLE SPEED + [03] ENGINE LOAD
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            ChassisPanel(modifier = Modifier.weight(1f)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModuleHeader(
                        indexTag = "[02]",
                        title = "SPEED"
                    )
                    WireframeSpeedDial(
                        value = displaySpeed,
                        maxValue = maxSpeed,
                        unit = speedUnit,
                        dialSize = 116.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.geoFix?.speedMps != null && sensors[ObdConstants.PID_VEHICLE_SPEED] == null) "SRC: GPS" else "PID: 010D",
                            style = TelemetryType.LabelSm,
                            color = SubGridText
                        )
                        Text(
                            text = "[GEAR: ${state.estimatedGear}]",
                            style = TelemetryType.LabelSm,
                            color = Chalk
                        )
                    }
                }
            }

            val minLoad = state.sessionMins[ObdConstants.PID_ENGINE_LOAD]
            val maxLoad = state.sessionPeaks[ObdConstants.PID_ENGINE_LOAD]
            ChassisPanel(modifier = Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleHeader(
                        indexTag = "[03]",
                        title = "LOAD"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 104.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GhostReadout(
                                valueText = load?.toInt()?.toString() ?: "--",
                                unitText = "%",
                                ghostPattern = "888",
                                valueStyle = TelemetryType.HeadlineXlMobile
                            )
                            Text(
                                text = "PID: 0x04",
                                style = TelemetryType.LabelSm,
                                color = SubGridText
                            )
                        }
                        VerticalSegmentedLadder(
                            fraction = (load ?: 0f) / 100f,
                            segments = 9,
                            height = 94.dp,
                            semanticsLabel = "Engine Load percentage"
                        )
                    }
                    Text(
                        text = if (minLoad != null && maxLoad != null) {
                            "[MIN ${minLoad.toInt()}% | MAX ${maxLoad.toInt()}%]"
                        } else {
                            "[MIN --% | MAX --%]"
                        },
                        style = TelemetryType.LabelSm,
                        color = SubGridText
                    )
                }
            }
        }

        // ROW: [04] COOLANT TEMP + [05] INTAKE AIR TEMP
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            val ectStatus = when {
                rawEct == null -> "[NO SIGNAL]"
                rawEct > 108f -> "[OVERHEAT]"
                rawEct < 65f -> "[WARMUP]"
                else -> "[NOMINAL]"
            }
            val ectColor = when {
                rawEct == null -> SubGridText
                rawEct > 108f -> Vermilion
                rawEct < 65f -> Amber
                else -> RacingGreen
            }
            ChassisPanel(modifier = Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleHeader(
                        indexTag = "[04]",
                        title = "ECT",
                        trailingText = "[+]"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        GhostReadout(
                            valueText = displayEct?.let { String.format(Locale.US, "%.0f", it) } ?: "--.-",
                            unitText = tempUnit,
                            ghostPattern = "888",
                            valueStyle = TelemetryType.HeadlineLg
                        )
                        Text(text = ectStatus, style = TelemetryType.LabelSm, color = ectColor)
                    }
                    SegmentedMeter(
                        fraction = ((rawEct ?: 0f) / 125f).coerceIn(0f, 1f),
                        segments = 8,
                        segmentHeight = 10.dp,
                        warningStartFraction = 0.78f,
                        dangerStartFraction = 0.88f,
                        semanticsLabel = "Coolant Temperature"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("COLD", style = TelemetryType.LabelSm, color = SubGridText)
                        Text("NORM", style = TelemetryType.LabelSm, color = SubGridText)
                        Text(if (state.useMetric) "115°C" else "240°F", style = TelemetryType.LabelSm, color = SubGridText)
                    }
                }
            }

            val ambDeltaText = if (rawIat != null && rawAmb != null) {
                val delta = rawIat - rawAmb
                val sign = if (delta >= 0f) "+" else ""
                "AMB ${sign}${delta.toInt()}°C"
            } else {
                "AMB --°"
            }
            ChassisPanel(modifier = Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModuleHeader(
                        indexTag = "[05]",
                        title = "IAT",
                        trailingText = "[+]"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        GhostReadout(
                            valueText = displayIat?.let { String.format(Locale.US, "%.0f", it) } ?: "--.-",
                            unitText = tempUnit,
                            ghostPattern = "888",
                            valueStyle = TelemetryType.HeadlineLg
                        )
                        Text(text = ambDeltaText, style = TelemetryType.LabelSm, color = Amber)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (mapKpa != null) "MAP: OK" else "MAP: STBY",
                            style = TelemetryType.LabelSm,
                            color = SubGridText
                        )
                        Text(
                            text = mapKpa?.let { String.format(Locale.US, "%.1f KPA", it) } ?: "--.- KPA",
                            style = TelemetryType.LabelSm,
                            color = Chalk
                        )
                    }
                }
            }
        }

        // [06] MAF AIR FLOW · SPARKLINE OSCILLOSCOPE MODULE
        val afrString = equivLambda?.takeIf { it > 0.1f }?.let {
            String.format(Locale.US, "AFR: %.1f:1", it * ObdConstants.STOICH_AFR_GASOLINE)
        } ?: "AFR: --.-:1"
        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleHeader(
                    indexTag = "[06]",
                    title = "MAF AIR FLOW",
                    trailingText = if (state.isFrozen) "[FROZEN]" else "LIVE TRACE",
                    trailingColor = if (state.isFrozen) Amber else Vermilion
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    GhostReadout(
                        valueText = maf?.let { String.format(Locale.US, "%.1f", it) } ?: "--.-",
                        unitText = "G/S",
                        ghostPattern = "888.8",
                        valueStyle = TelemetryType.HeadlineLg
                    )
                    Text(
                        text = afrString,
                        style = TelemetryType.LabelSm,
                        color = SubGridText
                    )
                }
                OscilloscopeTrace(
                    samples = state.mafTraceSamples,
                    height = 92.dp,
                    topLeftOverlay = "PID 0110 · SAMPLES: ${state.mafTraceSamples.size}",
                    bottomRightOverlay = if (state.mafTraceSamples.isNotEmpty()) "● TRACE ACTIVE" else "○ AWAITING STREAM",
                    semanticsDescription = "MAF air flow live oscilloscope"
                )
            }
        }

        // Additional user-selected custom/secondary sensors
        val primaryBentoPids = setOf(
            ObdConstants.PID_ENGINE_RPM,
            ObdConstants.PID_VEHICLE_SPEED,
            ObdConstants.PID_ENGINE_LOAD,
            ObdConstants.PID_COOLANT_TEMP,
            ObdConstants.PID_INTAKE_TEMP,
            ObdConstants.PID_MAF_FLOW
        )
        val extraSensors = state.allKnownSensors.filter {
            it.pid in state.selectedSensors && it.pid !in primaryBentoPids
        }
        if (extraSensors.isNotEmpty()) {
            ExtraSensorsGrid(
                sensors = extraSensors,
                readings = sensors
            )
        }

        // 4. HARDWARE ACTION STRIP · MECHANICAL POCKET OPERATOR CONTROLS
        HardwareActionStrip(
            state = state,
            onStartLog = onStartLog,
            onPauseLog = onPauseLog,
            onResumeLog = onResumeLog,
            onStopLog = onStopLog,
            onToggleFreezeFrame = onToggleFreezeFrame
        )
    }
}

@Composable
private fun VehicleMetaModule(
    state: DashboardUIState,
    onShowCarSelect: () -> Unit,
    onToggleTrackMode: () -> Unit,
    onRequestLocation: () -> Unit
) {
    val car = state.activeCar
    var elapsedRecSec by remember { mutableLongStateOf(0L) }
    val recState = state.loggingState

    LaunchedEffect(recState) {
        if (recState is LoggingState.Recording) {
            while (true) {
                elapsedRecSec = ((System.currentTimeMillis() - recState.startMs) / 1000L).coerceAtLeast(0L)
                delay(500L)
            }
        } else {
            elapsedRecSec = 0L
        }
    }

    ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SYS.XCAN · CHASSIS: ${car?.id?.take(6)?.uppercase() ?: "UNBOUND"}",
                    style = TelemetryType.LabelSm,
                    color = SubGridText
                )
                val locLabel = state.geoFix?.let {
                    String.format(Locale.US, "[+] %.4f° %.4f°", it.latitude, it.longitude)
                } ?: "[+] LOC: TAP FOR GPS"
                Box(
                    modifier = Modifier
                        .bounceClick(
                            role = Role.Button,
                            onClick = onRequestLocation
                        )
                        .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                        .background(ChassisHigh)
                        .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = locLabel,
                        style = TelemetryType.LabelSm,
                        color = if (state.geoFix != null) RacingGreen else Chalk
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(XCanTokens.CornerSmall))
                        .bounceClick(
                            role = Role.Button,
                            onClick = onShowCarSelect
                        )
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = car?.let { "${it.year} ${it.make} ${it.model}" }?.uppercase() ?: "TAP TO SELECT VEHICLE",
                        style = TelemetryType.HeadlineLg,
                        color = Chalk
                    )
                    Text(
                        text = "ODOMETER: ${car?.odometerKm ?: 0} KM",
                        style = TelemetryType.LabelSm,
                        color = SubGridText
                    )
                }
                TactileKey(
                    label = if (state.isTrackMode) "[TRACK: ON]" else "[TRACK MODE]",
                    variant = if (state.isTrackMode) TactileKeyVariant.VERMILION else TactileKeyVariant.CHARCOAL,
                    isActive = state.isTrackMode,
                    compact = true,
                    testTag = "btn_toggle_track_mode",
                    onClick = onToggleTrackMode,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                    .background(ChassisLowest)
                    .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val recLabel = when (recState) {
                    is LoggingState.Recording -> String.format(
                        Locale.US,
                        "● [REC %02d:%02d:%02d]",
                        elapsedRecSec / 3600,
                        (elapsedRecSec % 3600) / 60,
                        elapsedRecSec % 60
                    )
                    is LoggingState.Paused -> "❚❚ [REC PAUSED]"
                    LoggingState.Idle -> "○ [REC STANDBY]"
                }
                Text(
                    text = recLabel,
                    style = TelemetryType.LabelSm,
                    color = if (recState is LoggingState.Recording) Vermilion else SubGridText
                )
                val hzText = if (state.linkMetrics.pollingHz > 0f) {
                    String.format(Locale.US, "%.1fHZ OBD-II POLL", state.linkMetrics.pollingHz)
                } else {
                    "0.0HZ IDLE"
                }
                Text(
                    text = hzText,
                    style = TelemetryType.LabelSm,
                    color = if (state.isConnected) Chalk else SubGridText
                )
            }
        }
    }
}

@Composable
private fun AdapterConnectionModule(
    state: DashboardUIState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onShowConfig: () -> Unit,
    onShowLogs: () -> Unit
) {
    ChassisPanel(
        inverted = state.connectionStatus == ConnectionStatus.ERROR,
        contentPadding = PaddingValues(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (state.connectionStatus) {
                ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> {
                    TactileKey(
                        label = "Connect OBD-II",
                        icon = Icons.Filled.Bluetooth,
                        variant = TactileKeyVariant.VERMILION,
                        testTag = "btn_connect_obd",
                        onClick = onConnect,
                        modifier = Modifier.weight(1.6f)
                    )
                }
                ConnectionStatus.CONNECTING -> {
                    TactileKey(
                        label = "Connecting…",
                        enabled = false,
                        variant = TactileKeyVariant.AMBER,
                        testTag = "btn_connecting_obd",
                        onClick = {},
                        modifier = Modifier.weight(1.6f)
                    )
                }
                ConnectionStatus.CONNECTED -> {
                    TactileKey(
                        label = if (state.isVirtualSession) "Disconnect [SIM]" else "Disconnect",
                        variant = if (state.isVirtualSession) TactileKeyVariant.AMBER else TactileKeyVariant.CHARCOAL,
                        testTag = "btn_disconnect_obd",
                        onClick = onDisconnect,
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
            TactileKey(
                label = "PIDS",
                icon = Icons.Filled.Settings,
                compact = false,
                testTag = "btn_pid_config",
                onClick = onShowConfig,
                modifier = Modifier.weight(1f)
            )
            TactileKey(
                label = "TERM",
                icon = Icons.Filled.Terminal,
                compact = false,
                testTag = "btn_raw_logs",
                onClick = onShowLogs,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExtraSensorsGrid(
    sensors: List<ObdSensor>,
    readings: Map<String, Float>
) {
    Column(verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)) {
        sensors.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
            ) {
                pair.forEach { sensor ->
                    val v = readings[sensor.pid]
                    ChassisPanel(modifier = Modifier.weight(1f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModuleHeader(
                                indexTag = "[${sensor.pid}]",
                                title = sensor.displayName
                            )
                            GhostReadout(
                                valueText = v?.let { String.format(Locale.US, "%.1f", it) } ?: "--.-",
                                unitText = sensor.unit,
                                ghostPattern = "888.8",
                                valueStyle = TelemetryType.HeadlineLg
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HardwareActionStrip(
    state: DashboardUIState,
    onStartLog: () -> Unit,
    onPauseLog: () -> Unit,
    onResumeLog: () -> Unit,
    onStopLog: () -> Unit,
    onToggleFreezeFrame: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            when (state.loggingState) {
                LoggingState.Idle -> {
                    TactileKey(
                        label = "[REC LOG]",
                        icon = Icons.Filled.FiberManualRecord,
                        variant = if (state.isVirtualSession) TactileKeyVariant.CHARCOAL else TactileKeyVariant.VERMILION,
                        testTag = "btn_rec_log",
                        onClick = onStartLog,
                        modifier = Modifier.weight(1f)
                    )
                }
                is LoggingState.Recording -> {
                    TactileKey(
                        label = "[PAUSE]",
                        icon = Icons.Filled.Pause,
                        variant = TactileKeyVariant.AMBER,
                        onClick = onPauseLog,
                        modifier = Modifier.weight(0.55f)
                    )
                    TactileKey(
                        label = "[STOP]",
                        icon = Icons.Filled.Stop,
                        variant = TactileKeyVariant.VERMILION,
                        onClick = onStopLog,
                        modifier = Modifier.weight(0.55f)
                    )
                }
                is LoggingState.Paused -> {
                    TactileKey(
                        label = "[RESUME]",
                        icon = Icons.Filled.PlayArrow,
                        variant = TactileKeyVariant.CHALK,
                        onClick = onResumeLog,
                        modifier = Modifier.weight(0.55f)
                    )
                    TactileKey(
                        label = "[STOP]",
                        icon = Icons.Filled.Stop,
                        variant = TactileKeyVariant.VERMILION,
                        onClick = onStopLog,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }

            TactileKey(
                label = if (state.isFrozen) "[UNFREEZE]" else "[FREEZE FRAME]",
                icon = Icons.Filled.Pause,
                variant = if (state.isFrozen) TactileKeyVariant.CHALK else TactileKeyVariant.CHARCOAL,
                isActive = state.isFrozen,
                testTag = "btn_freeze_frame",
                onClick = onToggleFreezeFrame,
                modifier = Modifier.weight(1f)
            )
        }

        LinkFooterStrip(
            isConnected = state.isConnected,
            protocolLabel = state.linkMetrics.protocolName,
            supplyVoltage = state.linkMetrics.supplyVoltage,
            latencyMs = state.linkMetrics.latencyMs
        )
    }
}

internal fun formatTemp(celsius: Float, useMetric: Boolean): Float =
    if (useMetric) {
        celsius
    } else {
        (celsius * ObdConstants.CELSIUS_TO_FAHRENHEIT_SCALE) + ObdConstants.CELSIUS_TO_FAHRENHEIT_OFFSET
    }
