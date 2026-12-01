package com.pavloglez.xcan.feature.dashboard.presentation

import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.bluetooth.ScannedDevice
import com.pavloglez.xcan.core.data.LoggingState
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.GeoFix
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.model.MotionReading
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.model.SensorScanStatus
import com.pavloglez.xcan.core.model.TelemetryFrame
import com.pavloglez.xcan.core.model.TrackSessionState

data class DashboardUIState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val telemetry: TelemetryFrame? = null,
    val connectionLogs: List<String> = emptyList(),
    val discoveredDevices: List<ScannedDevice> = emptyList(),
    val isScanning: Boolean = false,
    val cars: List<CarProfile> = emptyList(),
    val activeCar: CarProfile? = null,
    val useMetric: Boolean = false,
    val supportedSensors: List<ObdSensor> = emptyList(),
    val sensorScanStatus: SensorScanStatus = SensorScanStatus.IDLE,
    val selectedSensors: Set<String> = emptySet(),
    val allKnownSensors: List<ObdSensor> = emptyList(),
    val loggingState: LoggingState = LoggingState.Idle,
    val isTrackMode: Boolean = false,
    val isFrozen: Boolean = false,
    val linkMetrics: LinkMetrics = LinkMetrics(),
    val sessionPeaks: Map<String, Float> = emptyMap(),
    val sessionMins: Map<String, Float> = emptyMap(),
    val mafTraceSamples: List<Float> = emptyList(),
    val geoFix: GeoFix? = null,
    val motion: MotionReading? = null,
    val estimatedGear: String = "--",
    val trackSession: TrackSessionState = TrackSessionState(),
    val isVirtualSession: Boolean = false
) {
    val isConnected: Boolean get() = connectionStatus == ConnectionStatus.CONNECTED
    val isConnecting: Boolean get() = connectionStatus == ConnectionStatus.CONNECTING
}
