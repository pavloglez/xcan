package com.pavloglez.xcan.feature.dashboard.ui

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
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalGasStation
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.GhostReadout
import com.pavloglez.xcan.core.ui.components.LinkFooterStrip
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.SegmentedMeter
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.rememberXCanHaptics
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.RacingGreenDark
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.dashboard.presentation.DashboardUIState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

@Composable
fun TrackModeContent(
    state: DashboardUIState,
    onMarkLap: () -> Unit,
    onPitIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberXCanHaptics()
    val sensors = state.telemetry?.sensors.orEmpty()
    val rpm = sensors[ObdConstants.PID_ENGINE_RPM]
    val rawSpeedKmh = sensors[ObdConstants.PID_VEHICLE_SPEED] ?: state.geoFix?.speedKmh
    val speedDisplay = rawSpeedKmh?.let { if (state.useMetric) it else it * ObdConstants.KMH_TO_MPH }
    val maxSpeedDisplay = state.trackSession.maxSpeedKmh.takeIf { it > 0f }?.let {
        if (state.useMetric) it else it * ObdConstants.KMH_TO_MPH
    }
    val speedUnit = if (state.useMetric) "KM/H" else "MPH"
    val tempUnit = if (state.useMetric) "°C" else "°F"

    val rawEct = sensors[ObdConstants.PID_COOLANT_TEMP]
    val rawOil = sensors[ObdConstants.PID_OIL_TEMP]
    val rawIat = sensors[ObdConstants.PID_INTAKE_TEMP]
    val sysVolt = sensors[ObdConstants.PID_CONTROL_VOLTAGE] ?: state.linkMetrics.supplyVoltage
    val tps = sensors[ObdConstants.PID_THROTTLE_POS]

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.trackSession.isActive) {
        while (state.trackSession.isActive) {
            nowMs = System.currentTimeMillis()
            delay(80L)
        }
    }

    val lapElapsedMs = state.trackSession.currentLapStartMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
    val deltaMs = state.trackSession.lastLapDeltaMs

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
    ) {
        // 1. TOP TRACK BANNER, ESCAPE HATCH & LAP DELTA
        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = "TRACK MODE",
                            dotColor = Vermilion,
                            pulsing = true,
                            accentColor = Vermilion
                        )
                        StatusPill(
                            label = "CIRCUIT",
                            value = String.format(Locale.US, "LAP %02d", state.trackSession.currentLapNumber)
                        )
                    }
                    TactileKey(
                        label = "EXIT TRACK",
                        icon = Icons.Filled.Close,
                        compact = true,
                        testTag = "btn_exit_track_top",
                        onClick = onPitIn
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                            .background(ChassisLowest)
                            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                            .padding(8.dp)
                    ) {
                        Text("LAP CLOCK", style = TelemetryType.LabelSm, color = SubGridText)
                        Text(
                            text = formatLapDuration(lapElapsedMs),
                            style = TelemetryType.HeadlineLg,
                            color = Chalk
                        )
                    }

                    val isFaster = (deltaMs ?: 0L) <= 0L
                    val deltaBg = when {
                        deltaMs == null -> ChassisLowest
                        isFaster -> RacingGreenDark
                        else -> ChassisLowest
                    }
                    val deltaColor = when {
                        deltaMs == null -> SubGridText
                        isFaster -> RacingGreen
                        else -> Vermilion
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                            .background(deltaBg)
                            .border(
                                XCanTokens.BorderHairline,
                                if (deltaMs != null) deltaColor else GridGray,
                                RoundedCornerShape(XCanTokens.CornerMicro)
                            )
                            .padding(8.dp)
                    ) {
                        Text("DELTA / REF BEST", style = TelemetryType.LabelSm, color = SubGridText)
                        val deltaStr = if (deltaMs != null) {
                            val sign = if (deltaMs <= 0L) "-" else "+"
                            String.format(Locale.US, "%s%.2fs", sign, abs(deltaMs) / 1000f)
                        } else {
                            "--.--s"
                        }
                        Text(
                            text = deltaStr,
                            style = TelemetryType.HeadlineLg,
                            color = deltaColor
                        )
                    }
                }
            }
        }

        // 2. SHIFT LIGHT ARRAY & RPM RIBBON
        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("[TACH SHIFT ARRAY] LIMIT 6,500", style = TelemetryType.LabelSm, color = SubGridText)
                    val peakRpm = maxOf(state.trackSession.peakRpm, state.sessionPeaks[ObdConstants.PID_ENGINE_RPM] ?: 0f)
                    Text(
                        text = if (peakRpm > 0f) "PEAK ${peakRpm.toInt()}" else "PEAK ----",
                        style = TelemetryType.LabelSm,
                        color = Amber
                    )
                }

                SegmentedMeter(
                    fraction = (rpm ?: 0f) / ObdConstants.DEFAULT_REDLINE_RPM,
                    segments = 12,
                    segmentHeight = 18.dp,
                    normalColor = RacingGreen,
                    warningStartFraction = 0.55f,
                    dangerStartFraction = 0.84f,
                    semanticsLabel = "Tachometer Shift Array"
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
                        valueStyle = TelemetryType.HeadlineXl
                    )
                    val shiftAdv = when {
                        rpm == null -> "STANDBY"
                        rpm >= 6200f -> "SHIFT UP!"
                        rpm >= 5200f -> "+1 READY"
                        else -> "HOLD GEAR"
                    }
                    Text(
                        text = "ADVISORY: $shiftAdv",
                        style = TelemetryType.LabelMd,
                        color = if ((rpm ?: 0f) >= 6200f) Vermilion else Chalk
                    )
                }
            }
        }

        // 3. MASSIVE PRIMARY TELEMETRY (GEAR PLATE & GROUND SPEED)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            ChassisPanel(
                inverted = true,
                modifier = Modifier.weight(0.85f)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ModuleHeader(
                        title = "GEAR",
                        trailingText = "EST",
                        inverted = true
                    )
                    Text(
                        text = state.estimatedGear,
                        style = TelemetryType.DisplayHero,
                        color = ChassisLowest
                    )
                    Text(
                        text = if ((rpm ?: 0f) >= 6200f) "UPSHIFT" else "ENGAGED",
                        style = TelemetryType.LabelSm,
                        color = Vermilion
                    )
                }
            }

            ChassisPanel(modifier = Modifier.weight(1.35f)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ModuleHeader(
                        title = "GROUND SPEED",
                        trailingText = if (state.geoFix != null) "GPS LOCKED" else "OBD-II",
                        trailingColor = if (state.geoFix != null) RacingGreen else SubGridText
                    )
                    GhostReadout(
                        valueText = speedDisplay?.toInt()?.toString() ?: "--",
                        unitText = speedUnit,
                        ghostPattern = "888",
                        valueStyle = TelemetryType.DisplayHero
                    )
                    Text(
                        text = maxSpeedDisplay?.let { "MAX SESSION: ${it.toInt()} $speedUnit" } ?: "MAX SESSION: -- $speedUnit",
                        style = TelemetryType.LabelSm,
                        color = SubGridText
                    )
                }
            }
        }

        // 4. PERIPHERAL VITAL ENGINE HEALTH & PEDAL / G-FORCE BARS
        val allNominal = (rawEct == null || rawEct < 108f) &&
            (rawOil == null || rawOil < 125f) &&
            (sysVolt == null || sysVolt >= 11.8f)

        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleHeader(
                    indexTag = "[VITALS]",
                    title = "ENGINE HEALTH",
                    trailingText = if (allNominal) "ALL NOMINAL" else "CHECK THRESHOLD",
                    trailingColor = if (allNominal) RacingGreen else Vermilion
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VitalMiniCell(
                        label = "COOLANT (ECT)",
                        value = rawEct?.let { String.format(Locale.US, "%.0f%s", formatTemp(it, state.useMetric), tempUnit) } ?: "--.-",
                        fraction = ((rawEct ?: 0f) / 120f).coerceIn(0f, 1f),
                        isAlert = (rawEct ?: 0f) > 108f,
                        modifier = Modifier.weight(1f)
                    )
                    VitalMiniCell(
                        label = "OIL TEMP (015C)",
                        value = rawOil?.let { String.format(Locale.US, "%.0f%s", formatTemp(it, state.useMetric), tempUnit) } ?: "--.-",
                        fraction = ((rawOil ?: 0f) / 140f).coerceIn(0f, 1f),
                        isAlert = (rawOil ?: 0f) > 125f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VitalMiniCell(
                        label = "INTAKE (IAT)",
                        value = rawIat?.let { String.format(Locale.US, "%.0f%s", formatTemp(it, state.useMetric), tempUnit) } ?: "--.-",
                        fraction = ((rawIat ?: 0f) / 80f).coerceIn(0f, 1f),
                        isAlert = (rawIat ?: 0f) > 60f,
                        modifier = Modifier.weight(1f)
                    )
                    VitalMiniCell(
                        label = "SYS VOLT",
                        value = sysVolt?.let { String.format(Locale.US, "%.1fV", it) } ?: "--.-V",
                        fraction = ((sysVolt ?: 0f) / 15.5f).coerceIn(0f, 1f),
                        isAlert = sysVolt != null && sysVolt < 11.8f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tps?.let { "THROTTLE INPUT (TPS): ${it.toInt()}%" } ?: "THROTTLE INPUT (TPS): --%",
                        style = TelemetryType.LabelSm,
                        color = Chalk
                    )
                    val gLabel = state.motion?.let {
                        String.format(Locale.US, "IMU: %.2fG", it.combinedG)
                    } ?: "IMU: --.--G"
                    Text(text = gLabel, style = TelemetryType.LabelSm, color = Amber)
                }
                SegmentedMeter(
                    fraction = (tps ?: 0f) / 100f,
                    segments = 10,
                    segmentHeight = 10.dp,
                    semanticsLabel = "Throttle Input"
                )
            }
        }

        // 5. OVERSIZED TACTILE COCKPIT ACTION BUTTONS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            TactileKey(
                label = "MARK LAP",
                subLabel = if (state.trackSession.startFinishGate == null) "SET S/F GATE" else "SPLIT LAP",
                icon = Icons.Filled.Flag,
                variant = TactileKeyVariant.VERMILION,
                testTag = "btn_mark_lap",
                onClick = {
                    haptics.confirm()
                    onMarkLap()
                },
                modifier = Modifier.weight(1.3f)
            )
            TactileKey(
                label = "PIT IN",
                subLabel = "EXIT TRACK",
                icon = Icons.Filled.LocalGasStation,
                variant = TactileKeyVariant.CHARCOAL,
                testTag = "btn_pit_in",
                onClick = onPitIn,
                modifier = Modifier.weight(1f)
            )
        }

        LinkFooterStrip(
            isConnected = state.isConnected,
            protocolLabel = state.linkMetrics.protocolName ?: "CAN HIGH-RATE",
            supplyVoltage = sysVolt,
            latencyMs = state.linkMetrics.latencyMs
        )
    }
}

@Composable
private fun VitalMiniCell(
    label: String,
    value: String,
    fraction: Float,
    isAlert: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(ChassisLowest)
            .border(
                XCanTokens.BorderHairline,
                if (isAlert) Vermilion else GridGray,
                RoundedCornerShape(XCanTokens.CornerMicro)
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = TelemetryType.LabelSm, color = SubGridText)
            Text(
                text = value,
                style = TelemetryType.LabelLg,
                color = if (isAlert) Vermilion else Chalk
            )
        }
        SegmentedMeter(
            fraction = fraction,
            segments = 6,
            segmentHeight = 6.dp,
            normalColor = if (isAlert) Vermilion else Color(0xFFE8E8E6),
            semanticsLabel = label
        )
    }
}

private fun formatLapDuration(durationMs: Long): String {
    val totalHundredths = durationMs / 10L
    val hundredths = totalHundredths % 100L
    val totalSec = durationMs / 1000L
    val sec = totalSec % 60L
    val min = totalSec / 60L
    return String.format(Locale.US, "%02d:%02d.%02d", min, sec, hundredths)
}
