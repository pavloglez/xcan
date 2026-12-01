package com.pavloglez.xcan.feature.canbus.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.can.CanIdAggregator
import com.pavloglez.xcan.core.data.CanBusRepository
import com.pavloglez.xcan.core.data.CanExportFormat
import com.pavloglez.xcan.core.model.CanFilter
import com.pavloglez.xcan.core.model.CanSessionSummary
import com.pavloglez.xcan.core.model.DiscoveryEvent
import com.pavloglez.xcan.core.model.DiscoveryOptions
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.MonitorConfig
import com.pavloglez.xcan.core.model.MonitorMode
import com.pavloglez.xcan.core.model.MonitorWarning
import com.pavloglez.xcan.core.model.TxDecision
import com.pavloglez.xcan.core.model.TxRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.OutputStream
import javax.inject.Inject

@HiltViewModel
class CanBusViewModel @Inject constructor(
    private val bleDataSource: BleDataSource,
    private val canBusRepository: CanBusRepository,
    private val dispatcherProvider: DispatcherProvider
) : ViewModel() {

    private val aggregator = CanIdAggregator()
    private var discoveryJob: Job? = null
    private var tableTickerJob: Job? = null
    private var pendingDeleteJob: Job? = null
    private var allObservedSessions: List<CanSessionSummary> = emptyList()

    private val _state = MutableStateFlow(CanBusUiState())
    val state: StateFlow<CanBusUiState> = _state.asStateFlow()

    private val _effect = MutableSharedFlow<CanBusEffect>(extraBufferCapacity = 16)
    val effect: Flow<CanBusEffect> = _effect.asSharedFlow()

    init {
        observeRepositoryStreams()
    }

    private fun observeRepositoryStreams() {
        viewModelScope.launch(dispatcherProvider.default) {
            bleDataSource.connectionState.collect { status ->
                _state.update { it.copy(connectionStatus = status) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            runCatching { bleDataSource.linkMetrics }.getOrNull()?.collect { metrics ->
                _state.update { it.copy(supplyVoltage = metrics.supplyVoltage) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.adapterCapabilities.collect { caps ->
                _state.update { it.copy(adapterCapabilities = caps) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.isMonitoring.collect { monitoring ->
                _state.update { it.copy(isMonitoring = monitoring) }
                if (monitoring) startTableSampler() else stopTableSampler()
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.isRecording.collect { recording ->
                _state.update { it.copy(isRecording = recording) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.monitorStats.collect { stats ->
                _state.update { it.copy(monitorStats = stats) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.gatewayStatus.collect { status ->
                _state.update { it.copy(gatewayStatus = status) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.isArmed.collect { armed ->
                _state.update { it.copy(isArmed = armed) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.lastVerifiedSpeedKph.collect { speed ->
                _state.update { it.copy(lastVerifiedSpeedKph = speed) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.liveFrames.collect { frame ->
                aggregator.onFrame(frame)
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.liveDidReadings.collect { reading ->
                _state.update { current ->
                    val updated = current.liveDidReadings
                        .filterNot { it.ecuResponseId == reading.ecuResponseId && it.did == reading.did } + reading
                    current.copy(liveDidReadings = updated)
                }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.monitorWarnings.collect { warning ->
                val message = when (warning) {
                    is MonitorWarning.BufferOverflow ->
                        "ELM BUFFER FULL (${warning.totalOverflows}x) — switch to Sharded Sweep or add an ID filter."
                    is MonitorWarning.BusError ->
                        "CAN bus error: ${warning.token}"
                    MonitorWarning.FilteredGatewayDetected ->
                        "Filtered Diagnostic Gateway detected (passive ATMA is silent). Switch to Gateway UDS Poll."
                }
                _state.update { it.copy(monitorBannerMessage = message) }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.observeSavedEcus().collect { saved ->
                if (_state.value.discoveredEcus.isEmpty() && saved.isNotEmpty()) {
                    _state.update { it.copy(discoveredEcus = saved) }
                }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.observeSessions().collect { sessions ->
                allObservedSessions = sessions
                _state.update { current ->
                    current.copy(
                        savedSessions = sessions.filterNot { it.id == current.pendingDeleteSessionId }
                    )
                }
            }
        }
        viewModelScope.launch(dispatcherProvider.default) {
            canBusRepository.observeTxAuditLogs().collect { logs ->
                _state.update { it.copy(txAuditLogs = logs) }
            }
        }
    }

    fun onIntent(intent: CanBusIntent) {
        when (intent) {
            is CanBusIntent.SelectTab -> _state.update { it.copy(selectedTab = intent.tab) }
            is CanBusIntent.SelectBusProfile -> _state.update { it.copy(selectedBusProfile = intent.profile) }
            is CanBusIntent.ToggleDeepSweep -> _state.update { it.copy(deepSweepEnabled = intent.enabled) }
            CanBusIntent.StartDiscovery -> startDiscovery()
            CanBusIntent.CancelDiscovery -> cancelDiscovery()
            is CanBusIntent.SelectMonitorMode -> _state.update { it.copy(monitorMode = intent.mode) }
            is CanBusIntent.UpdateHardwareFilter -> _state.update {
                it.copy(
                    activeFilterIdHex = intent.idHex.uppercase(),
                    activeFilterMaskHex = intent.maskHex.uppercase()
                )
            }
            CanBusIntent.StartMonitor -> startMonitor()
            CanBusIntent.StopMonitor -> canBusRepository.stopMonitor()
            CanBusIntent.SwitchToGatewayUdsMode -> {
                _state.update {
                    it.copy(
                        monitorMode = MonitorMode.GATEWAY_UDS_POLL,
                        monitorBannerMessage = null
                    )
                }
                startMonitor()
            }
            CanBusIntent.ClearMonitorTable -> {
                aggregator.clear()
                _state.update { it.copy(liveIdTable = emptyList(), liveDidReadings = emptyList()) }
            }
            CanBusIntent.ToggleRecording -> toggleRecording()
            CanBusIntent.DismissBanner -> _state.update { it.copy(monitorBannerMessage = null) }
            is CanBusIntent.ArmTransmitter -> {
                val ok = canBusRepository.armTransmitter(intent.confirmationText)
                if (!ok) {
                    _effect.tryEmit(CanBusEffect.ShowMessage("Type ARM in uppercase to unlock active TX."))
                } else {
                    refreshVehicleSpeed()
                }
            }
            CanBusIntent.DisarmTransmitter -> canBusRepository.disarmTransmitter()
            CanBusIntent.RefreshVehicleSpeed -> refreshVehicleSpeed()
            is CanBusIntent.UpdateTxFields -> _state.update {
                it.copy(
                    txTargetIdHex = intent.targetIdHex.uppercase(),
                    txResponseIdHex = intent.responseIdHex.uppercase(),
                    txServiceIdHex = intent.serviceIdHex.uppercase(),
                    txPayloadHex = intent.payloadHex.uppercase(),
                    txRawMode = intent.rawMode
                )
            }
            is CanBusIntent.ApplyUdsPreset -> _state.update {
                it.copy(
                    txRawMode = false,
                    txServiceIdHex = intent.serviceIdHex,
                    txPayloadHex = intent.payloadHex
                )
            }
            CanBusIntent.SendTx -> sendTx()
            is CanBusIntent.DeleteSession -> scheduleSessionDelete(intent.sessionId)
            CanBusIntent.UndoDeleteSession -> {
                pendingDeleteJob?.cancel()
                pendingDeleteJob = null
                _state.update { current ->
                    current.copy(
                        pendingDeleteSessionId = null,
                        savedSessions = allObservedSessions
                    )
                }
            }
            is CanBusIntent.RequestExport -> {
                val suggested = "xcan_${intent.sessionId.take(8)}.${intent.format.extension}"
                _effect.tryEmit(CanBusEffect.LaunchExportFilePicker(intent.sessionId, intent.format, suggested))
            }
        }
    }

    fun exportToStream(sessionId: String, format: CanExportFormat, outputStream: OutputStream) {
        viewModelScope.launch(dispatcherProvider.io) {
            try {
                val count = canBusRepository.exportSession(sessionId, format, outputStream)
                _effect.tryEmit(CanBusEffect.ShowMessage("Exported $count frames (${format.name})."))
            } catch (e: Exception) {
                _effect.tryEmit(CanBusEffect.ShowMessage("Export failed: ${e.message}"))
            }
        }
    }

    private fun startDiscovery() {
        if (!_state.value.isConnected) {
            _effect.tryEmit(CanBusEffect.ShowMessage("Connect a BLE ELM327 or STN adapter first."))
            return
        }
        discoveryJob?.cancel()
        val current = _state.value
        val options = DiscoveryOptions(
            busProfile = current.selectedBusProfile,
            deepPhysicalSweep = current.deepSweepEnabled
        )
        _state.update {
            it.copy(
                discoveryStatus = DiscoveryStatus.Scanning(0, 1, "7DF"),
                discoveredEcus = emptyList()
            )
        }
        discoveryJob = viewModelScope.launch(dispatcherProvider.io) {
            canBusRepository.discoverEcus(options).collect { event ->
                when (event) {
                    is DiscoveryEvent.Progress -> _state.update {
                        it.copy(
                            discoveryStatus = DiscoveryStatus.Scanning(
                                checked = event.checked,
                                total = event.total,
                                currentIdHex = event.currentIdHex
                            )
                        )
                    }
                    is DiscoveryEvent.Found -> _state.update { s ->
                        val updated = s.discoveredEcus
                            .filterNot { it.responseId == event.ecu.responseId } + event.ecu
                        s.copy(discoveredEcus = updated.sortedBy { it.responseId })
                    }
                    is DiscoveryEvent.Done -> _state.update {
                        it.copy(
                            discoveryStatus = DiscoveryStatus.Completed,
                            discoveredEcus = event.ecus
                        )
                    }
                    is DiscoveryEvent.Failed -> _state.update {
                        it.copy(discoveryStatus = DiscoveryStatus.Error(event.reason))
                    }
                }
            }
        }
    }

    private fun cancelDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        _state.update { it.copy(discoveryStatus = DiscoveryStatus.Idle) }
    }

    private fun startMonitor() {
        if (!_state.value.isConnected) {
            _effect.tryEmit(CanBusEffect.ShowMessage("Connect a BLE adapter before monitoring."))
            return
        }
        val current = _state.value
        val filter = parseOptionalFilter(
            current.activeFilterIdHex,
            current.activeFilterMaskHex,
            current.selectedBusProfile.isExtended
        )
        val config = MonitorConfig(
            busProfile = current.selectedBusProfile,
            mode = current.monitorMode,
            hardwareFilter = filter,
            udsTargetEcu = current.discoveredEcus.firstOrNull()
        )
        _state.update { it.copy(monitorBannerMessage = null) }
        canBusRepository.startMonitor(config)
    }

    private fun toggleRecording() {
        viewModelScope.launch(dispatcherProvider.io) {
            val isVirtual = canBusRepository.isVirtualSession.value
            if (isVirtual) {
                _effect.tryEmit(CanBusEffect.ShowMessage("VIRTUAL DEMO MODE — CAN capture saving disabled"))
                return@launch
            }
            if (_state.value.isRecording) {
                canBusRepository.stopRecording()
                _effect.tryEmit(CanBusEffect.ShowMessage("CAN capture saved to encrypted storage."))
            } else {
                val profile = _state.value.selectedBusProfile
                canBusRepository.startRecording("Capture ${profile.shortName}", profile)
                _effect.tryEmit(CanBusEffect.ShowMessage("Recording CAN frames..."))
            }
        }
    }

    private fun refreshVehicleSpeed() {
        viewModelScope.launch(dispatcherProvider.io) {
            canBusRepository.refreshVehicleSpeedKph()
        }
    }

    private fun sendTx() {
        val current = _state.value
        if (!current.isConnected) {
            _effect.tryEmit(CanBusEffect.ShowMessage("Connect a BLE adapter first."))
            return
        }
        val targetId = current.txTargetIdHex.trim().toIntOrNull(16)
        val payloadBytes = parseHexBytes(current.txPayloadHex)
        if (targetId == null || payloadBytes == null) {
            _effect.tryEmit(CanBusEffect.ShowMessage("Invalid hex CAN ID or payload."))
            return
        }

        val isExtended = current.selectedBusProfile.isExtended || current.txTargetIdHex.trim().length > 3
        val request: TxRequest = if (current.txRawMode) {
            TxRequest.RawFrame(targetId = targetId, isExtended = isExtended, payload = payloadBytes)
        } else {
            val respId = current.txResponseIdHex.trim().toIntOrNull(16) ?: (targetId + 8)
            val sid = current.txServiceIdHex.trim().toIntOrNull(16)
            if (sid == null) {
                _effect.tryEmit(CanBusEffect.ShowMessage("Invalid hex UDS Service ID."))
                return
            }
            TxRequest.UdsCommand(
                targetId = targetId,
                expectedResponseId = respId,
                isExtended = isExtended,
                serviceId = sid,
                payload = payloadBytes
            )
        }

        _state.update { it.copy(txInFlight = true) }
        viewModelScope.launch(dispatcherProvider.io) {
            val result = canBusRepository.transmit(request)
            _state.update { it.copy(txInFlight = false, lastTxResult = result) }
            val decision = result.decision
            if (decision is TxDecision.Denied) {
                _effect.tryEmit(CanBusEffect.ShowMessage(decision.reason))
            }
        }
    }

    private fun startTableSampler() {
        if (tableTickerJob?.isActive == true) return
        tableTickerJob = viewModelScope.launch(dispatcherProvider.default) {
            while (isActive) {
                _state.update { it.copy(liveIdTable = aggregator.snapshot()) }
                delay(TABLE_SAMPLE_INTERVAL_MS)
            }
        }
    }

    private fun stopTableSampler() {
        tableTickerJob?.cancel()
        tableTickerJob = null
        _state.update { it.copy(liveIdTable = aggregator.snapshot()) }
    }

    private fun parseOptionalFilter(idHex: String, maskHex: String, isExtended: Boolean): CanFilter? {
        val cleanId = idHex.trim()
        if (cleanId.isEmpty()) return null
        val id = cleanId.toIntOrNull(16) ?: return null
        val defaultMask = if (isExtended) 0x1FFFFFFF else 0x7FF
        val mask = maskHex.trim().toIntOrNull(16) ?: defaultMask
        return CanFilter(filterId = id, mask = mask, isExtended = isExtended)
    }

    private fun parseHexBytes(hex: String): List<Byte>? {
        val clean = hex.replace(" ", "").trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length % 2 != 0) return null
        val out = ArrayList<Byte>(clean.length / 2)
        for (i in clean.indices step 2) {
            val b = clean.substring(i, i + 2).toIntOrNull(16) ?: return null
            out.add(b.toByte())
        }
        return out
    }

    private fun scheduleSessionDelete(sessionId: String) {
        val previousPending = _state.value.pendingDeleteSessionId
        pendingDeleteJob?.cancel()
        if (previousPending != null && previousPending != sessionId) {
            viewModelScope.launch(dispatcherProvider.io) {
                canBusRepository.deleteSession(previousPending)
            }
        }
        _state.update { current ->
            current.copy(
                pendingDeleteSessionId = sessionId,
                savedSessions = allObservedSessions.filterNot { it.id == sessionId }
            )
        }
        pendingDeleteJob = viewModelScope.launch(dispatcherProvider.default) {
            delay(UNDO_DELETE_WINDOW_MS)
            if (_state.value.pendingDeleteSessionId == sessionId) {
                _state.update { it.copy(pendingDeleteSessionId = null) }
                canBusRepository.deleteSession(sessionId)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        discoveryJob?.cancel()
        tableTickerJob?.cancel()
        pendingDeleteJob?.cancel()
        canBusRepository.stopMonitor()
        canBusRepository.disarmTransmitter()
    }

    companion object {
        private const val TABLE_SAMPLE_INTERVAL_MS = 100L // 10 Hz UI sampling
        internal const val UNDO_DELETE_WINDOW_MS = 5_000L
    }
}
