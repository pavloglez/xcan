package com.pavloglez.xcan.core.data

import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.CanSessionSummary
import com.pavloglez.xcan.core.model.DiscoveryEvent
import com.pavloglez.xcan.core.model.DiscoveryOptions
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.MonitorConfig
import com.pavloglez.xcan.core.model.MonitorStats
import com.pavloglez.xcan.core.model.MonitorWarning
import com.pavloglez.xcan.core.model.TxAuditRecord
import com.pavloglez.xcan.core.model.TxRequest
import com.pavloglez.xcan.core.model.TxResult
import com.pavloglez.xcan.core.model.UdsDidReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.OutputStream

enum class CanExportFormat(val extension: String, val mimeType: String) {
    CANDUMP("log", "text/plain"),
    CSV("csv", "text/csv")
}

interface CanBusRepository {
    val adapterCapabilities: StateFlow<AdapterCapabilities?>
    val isVirtualSession: StateFlow<Boolean>
        get() = FALSE_STATE
    val liveFrames: Flow<CanFrame>
    val liveDidReadings: Flow<UdsDidReading>
    val monitorWarnings: Flow<MonitorWarning>
    val monitorStats: StateFlow<MonitorStats>
    val gatewayStatus: StateFlow<GatewayStatus>
    val isMonitoring: StateFlow<Boolean>
    val isRecording: StateFlow<Boolean>
    val isArmed: StateFlow<Boolean>
    val lastVerifiedSpeedKph: StateFlow<Float?>

    fun observeSavedEcus(): Flow<List<EcuNode>>
    fun observeSessions(): Flow<List<CanSessionSummary>>
    fun observeTxAuditLogs(): Flow<List<TxAuditRecord>>

    fun discoverEcus(options: DiscoveryOptions): Flow<DiscoveryEvent>
    fun startMonitor(config: MonitorConfig)
    fun stopMonitor()

    suspend fun startRecording(sessionName: String, busProfile: CanBusProfile): String
    suspend fun stopRecording()
    suspend fun deleteSession(sessionId: String)
    suspend fun exportSession(sessionId: String, format: CanExportFormat, output: OutputStream): Long

    fun armTransmitter(confirmationText: String): Boolean
    fun disarmTransmitter()
    suspend fun refreshVehicleSpeedKph(): Float?
    suspend fun transmit(request: TxRequest): TxResult

    companion object {
        private val FALSE_STATE: StateFlow<Boolean> = MutableStateFlow(false)
    }
}
