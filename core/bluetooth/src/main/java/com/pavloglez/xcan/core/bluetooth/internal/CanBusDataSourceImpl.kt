package com.pavloglez.xcan.core.bluetooth.internal

import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.bluetooth.CanBusDataSource
import com.pavloglez.xcan.core.bluetooth.ElmTransport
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CanBusDataSourceImpl @Inject constructor(
    private val transport: ElmTransport,
    private val bleDataSource: BleDataSource,
    private val discoveryEngine: EcuDiscoveryEngine,
    private val monitorSession: CanMonitorSession,
    private val transmitter: CanTransmitter
) : CanBusDataSource {

    override val adapterCapabilities: StateFlow<AdapterCapabilities?> = transport.adapterCapabilities
    override val isVirtualSession: StateFlow<Boolean> = transport.isVirtual
    override val frames: Flow<CanFrame> = monitorSession.frames
    override val didReadings: Flow<UdsDidReading> = monitorSession.didReadings
    override val warnings: Flow<MonitorWarning> = monitorSession.warnings
    override val monitorStats: StateFlow<MonitorStats> = monitorSession.stats
    override val gatewayStatus: StateFlow<GatewayStatus> = monitorSession.gatewayStatus
    override val isMonitoring: StateFlow<Boolean> = monitorSession.isMonitoring
    override val isArmed: StateFlow<Boolean> = transmitter.isArmed
    override val lastVerifiedSpeedKph: StateFlow<Float?> = transmitter.lastVerifiedSpeedKph
    override val txAuditEvents: Flow<TxAuditRecord> = transmitter.auditEvents

    override fun discoverEcus(options: DiscoveryOptions): Flow<DiscoveryEvent> {
        return discoveryEngine.discover(options)
            .onStart {
                monitorSession.stop()
                bleDataSource.setPollingPaused(true)
            }
            .onCompletion {
                bleDataSource.setPollingPaused(false)
            }
    }

    override fun startMonitor(config: MonitorConfig) {
        bleDataSource.setPollingPaused(true)
        monitorSession.start(config)
    }

    override fun stopMonitor() {
        monitorSession.stop()
        bleDataSource.setPollingPaused(false)
    }

    override fun armTransmitter(confirmationText: String): Boolean =
        transmitter.arm(confirmationText)

    override fun disarmTransmitter() {
        transmitter.disarm()
    }

    override suspend fun refreshVehicleSpeedKph(): Float? {
        bleDataSource.setPollingPaused(true)
        return try {
            transmitter.refreshVehicleSpeedKph()
        } finally {
            if (!monitorSession.isMonitoring.value) {
                bleDataSource.setPollingPaused(false)
            }
        }
    }

    override suspend fun transmit(request: TxRequest): TxResult {
        val wasMonitoring = monitorSession.isMonitoring.value
        if (wasMonitoring) monitorSession.stop()
        bleDataSource.setPollingPaused(true)
        return try {
            transmitter.transmit(request)
        } finally {
            bleDataSource.setPollingPaused(false)
        }
    }
}
