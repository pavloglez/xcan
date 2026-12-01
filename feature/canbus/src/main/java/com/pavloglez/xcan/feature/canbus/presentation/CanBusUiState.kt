package com.pavloglez.xcan.feature.canbus.presentation

import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.data.CanExportFormat
import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.CanIdSummary
import com.pavloglez.xcan.core.model.CanSessionSummary
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.MonitorMode
import com.pavloglez.xcan.core.model.MonitorStats
import com.pavloglez.xcan.core.model.TxAuditRecord
import com.pavloglez.xcan.core.model.TxResult
import com.pavloglez.xcan.core.model.UdsDidReading

enum class CanBusTab(val title: String) {
    ECU_MAP("ECU Map"),
    MONITOR("Monitor"),
    TX_CONSOLE("TX / UDS"),
    CAPTURES("Captures")
}

sealed interface DiscoveryStatus {
    data object Idle : DiscoveryStatus
    data class Scanning(val checked: Int, val total: Int, val currentIdHex: String) : DiscoveryStatus
    data object Completed : DiscoveryStatus
    data class Error(val message: String) : DiscoveryStatus
}

data class CanBusUiState(
    val selectedTab: CanBusTab = CanBusTab.ECU_MAP,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val adapterCapabilities: AdapterCapabilities? = null,
    val selectedBusProfile: CanBusProfile = CanBusProfile.HS_CAN_11_500,
    val deepSweepEnabled: Boolean = false,
    val discoveryStatus: DiscoveryStatus = DiscoveryStatus.Idle,
    val discoveredEcus: List<EcuNode> = emptyList(),
    val monitorMode: MonitorMode = MonitorMode.RAW_SNIFF,
    val isMonitoring: Boolean = false,
    val isRecording: Boolean = false,
    val monitorStats: MonitorStats = MonitorStats(),
    val gatewayStatus: GatewayStatus = GatewayStatus.UNKNOWN,
    val activeFilterIdHex: String = "",
    val activeFilterMaskHex: String = "7FF",
    val liveIdTable: List<CanIdSummary> = emptyList(),
    val liveDidReadings: List<UdsDidReading> = emptyList(),
    val monitorBannerMessage: String? = null,
    val isArmed: Boolean = false,
    val lastVerifiedSpeedKph: Float? = null,
    val txTargetIdHex: String = "7E0",
    val txResponseIdHex: String = "7E8",
    val txServiceIdHex: String = "22",
    val txPayloadHex: String = "F190",
    val txRawMode: Boolean = false,
    val txInFlight: Boolean = false,
    val lastTxResult: TxResult? = null,
    val txAuditLogs: List<TxAuditRecord> = emptyList(),
    val savedSessions: List<CanSessionSummary> = emptyList(),
    val pendingDeleteSessionId: String? = null,
    val supplyVoltage: Float? = null
) {
    val isConnected: Boolean get() = connectionStatus == ConnectionStatus.CONNECTED
}

sealed interface CanBusIntent {
    data class SelectTab(val tab: CanBusTab) : CanBusIntent
    data class SelectBusProfile(val profile: CanBusProfile) : CanBusIntent
    data class ToggleDeepSweep(val enabled: Boolean) : CanBusIntent
    data object StartDiscovery : CanBusIntent
    data object CancelDiscovery : CanBusIntent

    data class SelectMonitorMode(val mode: MonitorMode) : CanBusIntent
    data class UpdateHardwareFilter(val idHex: String, val maskHex: String) : CanBusIntent
    data object StartMonitor : CanBusIntent
    data object StopMonitor : CanBusIntent
    data object SwitchToGatewayUdsMode : CanBusIntent
    data object ClearMonitorTable : CanBusIntent
    data object ToggleRecording : CanBusIntent
    data object DismissBanner : CanBusIntent

    data class ArmTransmitter(val confirmationText: String) : CanBusIntent
    data object DisarmTransmitter : CanBusIntent
    data object RefreshVehicleSpeed : CanBusIntent
    data class UpdateTxFields(
        val targetIdHex: String,
        val responseIdHex: String,
        val serviceIdHex: String,
        val payloadHex: String,
        val rawMode: Boolean
    ) : CanBusIntent
    data class ApplyUdsPreset(val serviceIdHex: String, val payloadHex: String) : CanBusIntent
    data object SendTx : CanBusIntent

    data class DeleteSession(val sessionId: String) : CanBusIntent
    data object UndoDeleteSession : CanBusIntent
    data class RequestExport(val sessionId: String, val format: CanExportFormat) : CanBusIntent
}

sealed interface CanBusEffect {
    data class ShowMessage(val message: String) : CanBusEffect
    data class LaunchExportFilePicker(
        val sessionId: String,
        val format: CanExportFormat,
        val suggestedFileName: String
    ) : CanBusEffect
}
