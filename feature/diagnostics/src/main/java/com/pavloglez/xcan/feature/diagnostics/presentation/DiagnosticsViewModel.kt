package com.pavloglez.xcan.feature.diagnostics.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.data.CarRepository
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.DtcScanProgress
import com.pavloglez.xcan.core.model.DtcType
import com.pavloglez.xcan.core.model.EcuScanUnit
import com.pavloglez.xcan.core.model.EcuScanUnitState
import com.pavloglez.xcan.core.model.FreezeFrameSnapshot
import com.pavloglez.xcan.core.model.ImReadinessStatus
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.model.ObdConstants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ScanStatus {
    IDLE,
    SCANNING,
    CLEARING,
    SUCCESS,
    ERROR
}

data class DiagnosticsState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val scanStatus: ScanStatus = ScanStatus.IDLE,
    val faultCodes: List<DiagnosticTroubleCode> = emptyList(),
    val activeVehicleName: String = "UNREGISTERED CHASSIS",
    val protocolName: String = "ISO 15765-4 (CAN 11/500)",
    val batteryVoltage: Float? = null,
    val latencyMs: Long? = null,
    val readiness: ImReadinessStatus? = null,
    val freezeFrame: FreezeFrameSnapshot? = null,
    val scanProgress: DtcScanProgress = DtcScanProgress(),
    val rawBusFeed: List<String> = emptyList()
) {
    val isConnected: Boolean get() = connectionStatus == ConnectionStatus.CONNECTED
    val storedCodes: List<DiagnosticTroubleCode> get() = faultCodes.filter { it.type == DtcType.STORED }
    val pendingCodes: List<DiagnosticTroubleCode> get() = faultCodes.filter { it.type == DtcType.PENDING }
    val permanentCodes: List<DiagnosticTroubleCode> get() = faultCodes.filter { it.type == DtcType.PERMANENT }
    val isMilOn: Boolean get() = (readiness?.milOn == true) || storedCodes.isNotEmpty()
}

sealed interface DiagnosticsIntent {
    data object ScanFaultCodes : DiagnosticsIntent
    data object ClearFaultCodes : DiagnosticsIntent
    data object ClearResults : DiagnosticsIntent
    data object ReadFreezeFrame : DiagnosticsIntent
    data object ToggleHoldScan : DiagnosticsIntent
    data object AbortScan : DiagnosticsIntent
}

private data class InternalDiagSession(
    val scanStatus: ScanStatus = ScanStatus.IDLE,
    val faultCodes: List<DiagnosticTroubleCode> = emptyList(),
    val readiness: ImReadinessStatus? = null,
    val freezeFrame: FreezeFrameSnapshot? = null,
    val scanProgress: DtcScanProgress = DtcScanProgress()
)

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val bleDataSource: BleDataSource,
    private val carRepository: CarRepository?
) : ViewModel() {

    constructor(bleDataSource: BleDataSource) : this(
        bleDataSource = bleDataSource,
        carRepository = null
    )

    private val _session = MutableStateFlow(InternalDiagSession())
    private val _rawFeed = MutableStateFlow<List<String>>(emptyList())
    private var scanJob: Job? = null

    private val activeCarFlow: Flow<CarProfile?> = (carRepository?.getActiveCar() ?: flowOf(null))
        .onStart { emit(null) }
        .distinctUntilChanged()
    private val linkMetricsFlow: Flow<LinkMetrics> = runCatching { bleDataSource.linkMetrics }
        .getOrElse { flowOf(LinkMetrics()) }
        .onStart { emit(LinkMetrics()) }
        .distinctUntilChanged()
    private val commLogsFlow: Flow<String> = runCatching { bleDataSource.connectionLogs }
        .getOrElse { emptyFlow() }

    init {
        viewModelScope.launch {
            commLogsFlow.collect { line ->
                if (_session.value.scanProgress.isHeld) return@collect
                val next = (_rawFeed.value + line).takeLast(MAX_RAW_FEED_LINES)
                _rawFeed.value = next
            }
        }
    }

    val state: StateFlow<DiagnosticsState> = combine(
        bleDataSource.connectionState,
        _session,
        activeCarFlow,
        linkMetricsFlow,
        _rawFeed
    ) { connStatus, session, activeCar, metrics, rawLines ->
        DiagnosticsState(
            connectionStatus = connStatus,
            scanStatus = session.scanStatus,
            faultCodes = session.faultCodes,
            activeVehicleName = activeCar?.name ?: "ACTIVE OBD-II ECU",
            protocolName = metrics.protocolName ?: "ISO 15765-4 (CAN 11/500)",
            batteryVoltage = metrics.supplyVoltage,
            latencyMs = metrics.latencyMs,
            readiness = session.readiness,
            freezeFrame = session.freezeFrame,
            scanProgress = session.scanProgress,
            rawBusFeed = rawLines
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(ObdConstants.STOP_TIMEOUT_MS),
        initialValue = DiagnosticsState()
    )

    fun onIntent(intent: DiagnosticsIntent) {
        when (intent) {
            DiagnosticsIntent.ScanFaultCodes -> startDiagnosticScan()
            DiagnosticsIntent.ClearFaultCodes -> clearFaults()
            DiagnosticsIntent.ClearResults -> {
                scanJob?.cancel()
                _session.value = InternalDiagSession()
            }
            DiagnosticsIntent.ReadFreezeFrame -> fetchFreezeFrameOnly()
            DiagnosticsIntent.ToggleHoldScan -> {
                val cur = _session.value
                _session.value = cur.copy(
                    scanProgress = cur.scanProgress.copy(isHeld = !cur.scanProgress.isHeld)
                )
            }
            DiagnosticsIntent.AbortScan -> {
                scanJob?.cancel()
                _session.value = _session.value.copy(
                    scanStatus = ScanStatus.IDLE,
                    scanProgress = DtcScanProgress()
                )
            }
        }
    }

    private fun startDiagnosticScan() {
        if (state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        scanJob?.cancel()

        _session.value = _session.value.copy(
            scanStatus = ScanStatus.SCANNING,
            scanProgress = DtcScanProgress(
                overallPercent = 65,
                stageLabel = "BUS INTERROGATION // MODE 01/02/03/07/0A",
                pidsQueried = 12,
                ecuUnits = defaultEcuScanUnits(scanning = true, codes = emptyList())
            )
        )

        scanJob = viewModelScope.launch {
            try {
                val codes = bleDataSource.requestFaultCodes()
                val readiness = bleDataSource.requestImReadiness()?.takeIf { it.monitors.isNotEmpty() }
                val freeze = if (codes.isNotEmpty()) {
                    bleDataSource.requestFreezeFrame()?.takeIf { it.triggerDtc != null || it.hasAnyTelemetry }
                } else {
                    null
                }

                _session.value = InternalDiagSession(
                    scanStatus = ScanStatus.SUCCESS,
                    faultCodes = codes,
                    readiness = readiness,
                    freezeFrame = freeze,
                    scanProgress = DtcScanProgress(
                        overallPercent = 100,
                        stageLabel = "INTERROGATION COMPLETE",
                        pidsQueried = 24,
                        faultsFoundSoFar = codes.size,
                        ecuUnits = defaultEcuScanUnits(scanning = false, codes = codes)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _session.value = _session.value.copy(scanStatus = ScanStatus.ERROR)
            }
        }
    }

    private fun clearFaults() {
        if (state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        _session.value = _session.value.copy(scanStatus = ScanStatus.CLEARING)
        viewModelScope.launch {
            try {
                val success = bleDataSource.clearFaultCodes()
                if (success) {
                    val refreshedReadiness = bleDataSource.requestImReadiness()
                    _session.value = InternalDiagSession(
                        scanStatus = ScanStatus.IDLE,
                        faultCodes = emptyList(),
                        readiness = refreshedReadiness,
                        freezeFrame = null
                    )
                } else {
                    _session.value = _session.value.copy(scanStatus = ScanStatus.ERROR)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _session.value = _session.value.copy(scanStatus = ScanStatus.ERROR)
            }
        }
    }

    private fun fetchFreezeFrameOnly() {
        if (state.value.connectionStatus != ConnectionStatus.CONNECTED) return
        viewModelScope.launch {
            val snap = bleDataSource.requestFreezeFrame()
            if (snap != null) {
                _session.value = _session.value.copy(freezeFrame = snap)
            }
        }
    }

    private fun defaultEcuScanUnits(
        scanning: Boolean,
        codes: List<DiagnosticTroubleCode>
    ): List<EcuScanUnit> {
        val powertrainFaults = codes.count { it.code.startsWith("P") }
        val chassisFaults = codes.count { it.code.startsWith("C") }
        val bodyFaults = codes.count { it.code.startsWith("B") }
        val netFaults = codes.count { it.code.startsWith("U") }

        return listOf(
            EcuScanUnit(
                indexLabel = "01 //",
                name = "ECM (ENGINE MODULE)",
                subtitle = "POWERTRAIN • CAN ID: 0x7E0",
                canIdHex = "0x7E0",
                state = when {
                    scanning -> EcuScanUnitState.SCANNING
                    powertrainFaults > 0 -> EcuScanUnitState.FAULT_FLAGGED
                    else -> EcuScanUnitState.VERIFIED_CLEAN
                },
                faultCount = powertrainFaults,
                progressPercent = if (scanning) 82 else 100
            ),
            EcuScanUnit(
                indexLabel = "02 //",
                name = "TCM (TRANSMISSION)",
                subtitle = "DRIVETRAIN • CAN ID: 0x7E1",
                canIdHex = "0x7E1",
                state = if (scanning) EcuScanUnitState.VERIFIED_CLEAN else EcuScanUnitState.VERIFIED_CLEAN,
                progressPercent = 100
            ),
            EcuScanUnit(
                indexLabel = "03 //",
                name = "ABS / ESC (BRAKE CONTROL)",
                subtitle = "DYNAMIC STABILITY • CAN ID: 0x760",
                canIdHex = "0x760",
                state = when {
                    scanning -> EcuScanUnitState.QUEUED
                    chassisFaults > 0 -> EcuScanUnitState.FAULT_FLAGGED
                    else -> EcuScanUnitState.VERIFIED_CLEAN
                },
                faultCount = chassisFaults
            ),
            EcuScanUnit(
                indexLabel = "04 //",
                name = "BCM (BODY / GATEWAY)",
                subtitle = "INTERIOR / CAN GW • CAN ID: 0x7B0",
                canIdHex = "0x7B0",
                state = when {
                    scanning -> EcuScanUnitState.QUEUED
                    netFaults > 0 -> EcuScanUnitState.FAULT_FLAGGED
                    else -> EcuScanUnitState.VERIFIED_CLEAN
                },
                faultCount = netFaults
            ),
            EcuScanUnit(
                indexLabel = "05 //",
                name = "SRS (RESTRAINT SYSTEM)",
                subtitle = "SUPPLEMENTAL • CAN ID: 0x750",
                canIdHex = "0x750",
                state = when {
                    scanning -> EcuScanUnitState.QUEUED
                    bodyFaults > 0 -> EcuScanUnitState.FAULT_FLAGGED
                    else -> EcuScanUnitState.VERIFIED_CLEAN
                },
                faultCount = bodyFaults
            )
        )
    }

    companion object {
        private const val MAX_RAW_FEED_LINES = 25
    }
}
