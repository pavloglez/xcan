package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.DiscoveryEvent
import com.pavloglez.xcan.core.model.DiscoveryOptions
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

/**
 * High-level CAN bus hardware facade coordinating ECU discovery, passive/sharded monitoring,
 * gateway UDS polling, and safety-gated active transmission while pausing OBD polling safely.
 */
interface CanBusDataSource {
    val adapterCapabilities: StateFlow<AdapterCapabilities?>
    val isVirtualSession: StateFlow<Boolean>
        get() = FALSE_STATE
    val frames: Flow<CanFrame>
    val didReadings: Flow<UdsDidReading>
    val warnings: Flow<MonitorWarning>
    val monitorStats: StateFlow<MonitorStats>
    val gatewayStatus: StateFlow<GatewayStatus>
    val isMonitoring: StateFlow<Boolean>
    val isArmed: StateFlow<Boolean>
    val lastVerifiedSpeedKph: StateFlow<Float?>
    val txAuditEvents: Flow<TxAuditRecord>

    fun discoverEcus(options: DiscoveryOptions): Flow<DiscoveryEvent>
    fun startMonitor(config: MonitorConfig)
    fun stopMonitor()
    fun armTransmitter(confirmationText: String): Boolean
    fun disarmTransmitter()
    suspend fun refreshVehicleSpeedKph(): Float?
    suspend fun transmit(request: TxRequest): TxResult

    companion object {
        private val FALSE_STATE: StateFlow<Boolean> = MutableStateFlow(false)
    }
}
