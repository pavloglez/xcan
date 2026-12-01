package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.FreezeFrameSnapshot
import com.pavloglez.xcan.core.model.ImReadinessStatus
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.model.SensorScanStatus
import com.pavloglez.xcan.core.model.TelemetryFrame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ConnectionStatus {
    DISCONNECTED, CONNECTING, CONNECTED, ERROR
}

data class ScannedDevice(
    val name: String,
    val macAddress: String
)

interface BleDataSource {
    val connectionState: Flow<ConnectionStatus>
    val sensorScanStatus: Flow<SensorScanStatus>
    val telemetry: Flow<TelemetryFrame>
    val connectionLogs: Flow<String>
    val adapterCapabilities: StateFlow<AdapterCapabilities?>
    val isVirtualSession: StateFlow<Boolean>
        get() = FALSE_STATE
    val linkMetrics: Flow<LinkMetrics>
    fun scanForDevices(): Flow<List<ScannedDevice>>
    suspend fun connect(macAddress: String)
    suspend fun connectVirtual() = connect(BluetoothConstants.VIRTUAL_ADAPTER_ADDRESS)
    suspend fun disconnect()
    suspend fun requestFaultCodes(): List<DiagnosticTroubleCode>
    suspend fun clearFaultCodes(): Boolean
    suspend fun getSupportedSensors(): List<ObdSensor>
    fun setPollingPids(pids: List<String>)
    fun setPollingPaused(paused: Boolean)

    suspend fun requestImReadiness(): ImReadinessStatus? = null
    suspend fun requestFreezeFrame(): FreezeFrameSnapshot? = null
    suspend fun querySinglePid(pidCommand: String): Float? = null
    suspend fun applyPreferredProtocol(protocolCode: String): Boolean = false

    companion object {
        private val FALSE_STATE: StateFlow<Boolean> = MutableStateFlow(false)
    }
}
