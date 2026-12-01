package com.pavloglez.xcan.core.bluetooth.internal

import com.juul.kable.Scanner
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.bluetooth.DtcParser
import com.pavloglez.xcan.core.bluetooth.ElmResponse
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.bluetooth.FreezeFrameParser
import com.pavloglez.xcan.core.bluetooth.ObdCommandScheduler
import com.pavloglez.xcan.core.bluetooth.ObdParser
import com.pavloglez.xcan.core.bluetooth.PidBitmapParser
import com.pavloglez.xcan.core.bluetooth.ReadinessParser
import com.pavloglez.xcan.core.bluetooth.ScannedDevice
import com.pavloglez.xcan.core.bluetooth.TransportState
import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.DtcType
import com.pavloglez.xcan.core.model.FreezeFrameSnapshot
import com.pavloglez.xcan.core.model.ImReadinessStatus
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.model.SensorRepository
import com.pavloglez.xcan.core.model.SensorScanStatus
import com.pavloglez.xcan.core.model.TelemetryFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BleDataSourceImpl @Inject constructor(
    private val transport: ElmTransport,
    private val sensorRepo: SensorRepository,
    private val dispatcherProvider: DispatcherProvider,
    private val obdParser: ObdParser
) : BleDataSource {

    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val scheduler = ObdCommandScheduler()
    private val currentSensors = mutableMapOf<String, Float>()
    private val pollingPaused = AtomicBoolean(false)

    private var connectionJob: Job? = null
    private var pollingJob: Job? = null

    private val _sensorScanStatus = MutableStateFlow(SensorScanStatus.IDLE)
    override val sensorScanStatus: Flow<SensorScanStatus> = _sensorScanStatus.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetryFrame("init", System.currentTimeMillis(), emptyMap()))
    override val telemetry: Flow<TelemetryFrame> = _telemetry.asStateFlow()

    private val _linkMetrics = MutableStateFlow(LinkMetrics())
    override val linkMetrics: Flow<LinkMetrics> = _linkMetrics.asStateFlow()

    private val _localLogs = MutableSharedFlow<String>(extraBufferCapacity = BluetoothConstants.LOG_BUFFER_CAPACITY)
    override val connectionLogs: Flow<String> = merge(transport.logs, _localLogs)

    override val adapterCapabilities: StateFlow<AdapterCapabilities?> = transport.adapterCapabilities

    override val isVirtualSession: StateFlow<Boolean> = transport.isVirtual

    override val connectionState: Flow<ConnectionStatus> = transport.state.map { transportState ->
        when (transportState) {
            TransportState.Disconnected -> ConnectionStatus.DISCONNECTED
            TransportState.Initializing -> ConnectionStatus.CONNECTING
            TransportState.Ready, TransportState.Monitoring -> ConnectionStatus.CONNECTED
            is TransportState.Error -> ConnectionStatus.ERROR
        }
    }

    init {
        scheduler.updatePids(ObdConstants.DEFAULT_SELECTED_SENSORS.toList())
        observeTransportLifecycle()
    }

    private fun observeTransportLifecycle() {
        scope.launch {
            transport.state.collect { state ->
                when (state) {
                    TransportState.Ready -> {
                        probeLinkMetadata()
                        if (pollingJob?.isActive != true) {
                            startPolling()
                        }
                    }
                    TransportState.Disconnected, is TransportState.Error -> {
                        pollingJob?.cancel()
                        currentSensors.clear()
                        _sensorScanStatus.value = SensorScanStatus.IDLE
                        _linkMetrics.value = LinkMetrics()
                    }
                    TransportState.Initializing, TransportState.Monitoring -> {
                        // Polling loop checks transport.state == Ready before issuing commands
                    }
                }
            }
        }
    }

    private fun probeLinkMetadata() {
        scope.launch {
            val protoResp = transport.execute(BluetoothConstants.CMD_DESCRIBE_PROTOCOL, 1_500L)
            val protoName = if (protoResp is ElmResponse.Lines) {
                protoResp.lines.firstOrNull()?.removePrefix("AUTO,")?.trim()
            } else {
                null
            }
            val voltage = readAdapterVoltage()
            _linkMetrics.value = _linkMetrics.value.copy(
                supplyVoltage = voltage ?: _linkMetrics.value.supplyVoltage,
                protocolName = protoName ?: _linkMetrics.value.protocolName
            )
        }
    }

    private suspend fun readAdapterVoltage(): Float? {
        val resp = transport.execute(BluetoothConstants.CMD_READ_VOLTAGE, 1_500L)
        if (resp is ElmResponse.Lines) {
            val raw = resp.lines.firstOrNull().orEmpty()
            val match = Regex("([0-9]+\\.?[0-9]*)").find(raw)
            return match?.groupValues?.getOrNull(1)?.toFloatOrNull()
        }
        return null
    }

    override fun setPollingPids(pids: List<String>) {
        scheduler.updatePids(pids)
    }

    override fun setPollingPaused(paused: Boolean) {
        pollingPaused.set(paused)
    }

    private fun log(message: String) {
        _localLogs.tryEmit(message)
    }

    override fun scanForDevices(): Flow<List<ScannedDevice>> {
        return Scanner().advertisements
            .filter { advertisement ->
                val name = advertisement.name?.uppercase().orEmpty()
                BluetoothConstants.BLE_NAME_FILTERS.any { name.contains(it) }
            }
            .map { ScannedDevice(it.name ?: "Unknown OBD Device", it.address) }
            .scan(emptyList<ScannedDevice>()) { acc, device ->
                if (acc.any { it.macAddress == device.macAddress }) acc else acc + device
            }
            .catch { emit(emptyList()) }
    }

    override suspend fun connect(macAddress: String) {
        connectionJob?.cancel()
        pollingJob?.cancel()
        connectionJob = scope.launch {
            transport.connect(macAddress)
        }
    }

    override suspend fun connectVirtual() {
        connect(BluetoothConstants.VIRTUAL_ADAPTER_ADDRESS)
    }

    override suspend fun disconnect() {
        connectionJob?.cancel()
        pollingJob?.cancel()
        transport.disconnect()
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = scope.launch {
            var iteration = 0L
            var windowCount = 0
            var windowStartMs = System.currentTimeMillis()
            while (isActive) {
                if (pollingPaused.get() || transport.state.value != TransportState.Ready) {
                    delay(BluetoothConstants.IDLE_POLL_DELAY_MS)
                    continue
                }

                if (iteration > 0 && iteration % BluetoothConstants.VOLTAGE_POLL_INTERVAL == 0L &&
                    !currentSensors.containsKey(ObdConstants.PID_CONTROL_VOLTAGE)
                ) {
                    readAdapterVoltage()?.let { volts ->
                        _linkMetrics.value = _linkMetrics.value.copy(supplyVoltage = volts)
                    }
                }

                val pid = scheduler.getNextPidToPoll(iteration)
                iteration++
                if (pid == null) {
                    delay(BluetoothConstants.IDLE_POLL_DELAY_MS)
                    continue
                }

                val t0Ns = System.nanoTime()
                val response = transport.execute(pid, BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS)
                val rttMs = ((System.nanoTime() - t0Ns) / 1_000_000L).coerceAtLeast(1L)

                if (response is ElmResponse.Lines) {
                    for (line in response.lines) {
                        val trimmed = line.trim()
                        if (trimmed.startsWith("41", ignoreCase = true)) {
                            obdParser.parse(trimmed)?.let { (parsedPid, value) ->
                                currentSensors[parsedPid] = value
                                windowCount++
                                val nowMs = System.currentTimeMillis()
                                val elapsedWindowMs = nowMs - windowStartMs
                                val hz = if (elapsedWindowMs >= 500L) {
                                    val computed = (windowCount * 1000f) / elapsedWindowMs.coerceAtLeast(1L)
                                    windowCount = 0
                                    windowStartMs = nowMs
                                    computed
                                } else {
                                    _linkMetrics.value.pollingHz
                                }
                                val voltage = currentSensors[ObdConstants.PID_CONTROL_VOLTAGE]
                                    ?: _linkMetrics.value.supplyVoltage
                                _linkMetrics.value = _linkMetrics.value.copy(
                                    supplyVoltage = voltage,
                                    latencyMs = rttMs,
                                    pollingHz = hz
                                )
                                _telemetry.value = TelemetryFrame(
                                    id = UUID.randomUUID().toString(),
                                    timestampMs = nowMs,
                                    sensors = currentSensors.toMap()
                                )
                            }
                        }
                    }
                }
                val pollIntervalMs = if (transport.isVirtual.value) {
                    BluetoothConstants.VIRTUAL_TELEMETRY_POLL_INTERVAL_MS
                } else {
                    BluetoothConstants.TELEMETRY_POLL_INTERVAL_MS
                }
                delay(pollIntervalMs)
            }
        }
    }

    override suspend fun requestFaultCodes(): List<DiagnosticTroubleCode> {
        if (transport.state.value != TransportState.Ready) return emptyList()

        val wasPaused = pollingPaused.getAndSet(true)
        return try {
            val stored = queryDtcMode(BluetoothConstants.CMD_REQUEST_STORED_DTCS, DtcType.STORED)
            val pending = queryDtcMode(BluetoothConstants.CMD_REQUEST_PENDING_DTCS, DtcType.PENDING)
            val permanent = queryDtcMode(BluetoothConstants.CMD_REQUEST_PERMANENT_DTCS, DtcType.PERMANENT)
            stored + pending + permanent
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("DTC request failed: ${e.message}")
            emptyList()
        } finally {
            pollingPaused.set(wasPaused)
        }
    }

    override suspend fun requestImReadiness(): ImReadinessStatus? {
        if (transport.state.value != TransportState.Ready) return null
        val wasPaused = pollingPaused.getAndSet(true)
        return try {
            val resp = transport.execute(BluetoothConstants.CMD_READINESS_STATUS, BluetoothConstants.DTC_REQUEST_TIMEOUT_MS)
            if (resp is ElmResponse.Lines) {
                ReadinessParser.parse(resp.lines.joinToString("\r"))
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("Readiness request failed: ${e.message}")
            null
        } finally {
            pollingPaused.set(wasPaused)
        }
    }

    override suspend fun requestFreezeFrame(): FreezeFrameSnapshot? {
        if (transport.state.value != TransportState.Ready) return null
        val wasPaused = pollingPaused.getAndSet(true)
        return try {
            val triggerDtc = queryFreezePidRaw("020200")?.let { FreezeFrameParser.parseTriggerDtc(it) }
            val rpm = queryFreezePidRaw("020C00")?.let { FreezeFrameParser.parsePidValue(it, "0C") }
            val speed = queryFreezePidRaw("020D00")?.let { FreezeFrameParser.parsePidValue(it, "0D") }
            val stft = queryFreezePidRaw("020600")?.let { FreezeFrameParser.parsePidValue(it, "06") }
            val coolant = queryFreezePidRaw("020500")?.let { FreezeFrameParser.parsePidValue(it, "05") }
            val load = queryFreezePidRaw("020400")?.let { FreezeFrameParser.parsePidValue(it, "04") }
            val maf = queryFreezePidRaw("021000")?.let { FreezeFrameParser.parsePidValue(it, "10") }

            val snapshot = FreezeFrameSnapshot(
                frameNumber = 0,
                triggerDtc = triggerDtc,
                rpm = rpm,
                speedKmh = speed,
                shortTermFuelTrimPercent = stft,
                coolantCelsius = coolant,
                engineLoadPercent = load,
                mafGramsPerSec = maf
            )
            if (snapshot.triggerDtc != null || snapshot.hasAnyTelemetry) snapshot else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("Freeze frame request failed: ${e.message}")
            null
        } finally {
            pollingPaused.set(wasPaused)
        }
    }

    private suspend fun queryFreezePidRaw(command: String): String? {
        val resp = transport.execute(command, BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS)
        return if (resp is ElmResponse.Lines) resp.lines.joinToString("\r") else null
    }

    override suspend fun querySinglePid(pidCommand: String): Float? {
        if (transport.state.value != TransportState.Ready) return null
        val wasPaused = pollingPaused.getAndSet(true)
        return try {
            val resp = transport.execute(pidCommand, BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS)
            if (resp is ElmResponse.Lines) {
                resp.lines.firstNotNullOfOrNull { line ->
                    obdParser.parse(line.trim())?.second
                }
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            pollingPaused.set(wasPaused)
        }
    }

    override suspend fun applyPreferredProtocol(protocolCode: String): Boolean {
        if (transport.state.value != TransportState.Ready) return false
        val wasPaused = pollingPaused.getAndSet(true)
        return try {
            val cmd = when (protocolCode.uppercase()) {
                "AUTO" -> "ATSP0"
                "HS_CAN_11_500" -> "ATSP6"
                "HS_CAN_29_500" -> "ATSP7"
                "HS_CAN_11_250" -> "ATSP8"
                "HS_CAN_29_250" -> "ATSP9"
                else -> "ATSP0"
            }
            val resp = transport.execute(cmd, BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS)
            probeLinkMetadata()
            resp is ElmResponse.Lines
        } finally {
            pollingPaused.set(wasPaused)
        }
    }

    private suspend fun queryDtcMode(command: String, type: DtcType): List<DiagnosticTroubleCode> {
        val response = transport.execute(command, BluetoothConstants.DTC_REQUEST_TIMEOUT_MS)
        return when (response) {
            is ElmResponse.Lines -> DtcParser.parse(response.lines.joinToString("\r"), type)
            else -> emptyList()
        }
    }

    override suspend fun clearFaultCodes(): Boolean {
        if (transport.state.value != TransportState.Ready) return false

        val wasPaused = pollingPaused.getAndSet(true)
        return try {
            when (transport.execute(BluetoothConstants.CMD_CLEAR_DTCS, BluetoothConstants.DTC_REQUEST_TIMEOUT_MS)) {
                is ElmResponse.Lines, ElmResponse.NoData -> true
                else -> false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("Clear DTC failed: ${e.message}")
            false
        } finally {
            pollingPaused.set(wasPaused)
        }
    }

    override suspend fun getSupportedSensors(): List<ObdSensor> {
        if (transport.state.value != TransportState.Ready) {
            _sensorScanStatus.value = SensorScanStatus.IDLE
            return emptyList()
        }
        _sensorScanStatus.value = SensorScanStatus.SCANNING
        log("Scanning ECU for supported sensors...")

        val wasPaused = pollingPaused.getAndSet(true)
        val discoveredPids = mutableSetOf<String>()
        val discoveryBlocks = listOf(
            Triple(BluetoothConstants.CMD_PID_DISCOVERY_01_20, BluetoothConstants.RESP_PID_DISCOVERY_01_20, 0x01),
            Triple(BluetoothConstants.CMD_PID_DISCOVERY_21_40, BluetoothConstants.RESP_PID_DISCOVERY_21_40, 0x21),
            Triple(BluetoothConstants.CMD_PID_DISCOVERY_41_60, BluetoothConstants.RESP_PID_DISCOVERY_41_60, 0x41),
            Triple(BluetoothConstants.CMD_PID_DISCOVERY_61_80, BluetoothConstants.RESP_PID_DISCOVERY_61_80, 0x61),
            Triple(BluetoothConstants.CMD_PID_DISCOVERY_81_A0, BluetoothConstants.RESP_PID_DISCOVERY_81_A0, 0x81),
            Triple(BluetoothConstants.CMD_PID_DISCOVERY_A1_C0, BluetoothConstants.RESP_PID_DISCOVERY_A1_C0, 0xA1)
        )

        return try {
            for ((cmd, respPrefix, startPid) in discoveryBlocks) {
                val res = transport.execute(cmd, BluetoothConstants.PID_DISCOVERY_TIMEOUT_MS)
                val rawResponse = if (res is ElmResponse.Lines) res.lines.joinToString("") else ""
                val cleanResponse = rawResponse.replace(" ", "")
                    .replace("\r", "")
                    .replace(">", "")
                    .uppercase()

                val prefixIndex = cleanResponse.indexOf(respPrefix)
                if (prefixIndex != -1 && cleanResponse.length >= prefixIndex + respPrefix.length + 8) {
                    val bitmapHex = cleanResponse.substring(
                        prefixIndex + respPrefix.length,
                        prefixIndex + respPrefix.length + 8
                    )
                    val blockPids = PidBitmapParser.parse(bitmapHex, startPid)
                    discoveredPids.addAll(blockPids)
                    log("Discovered ${blockPids.size} PIDs in range $cmd (bitmap: $bitmapHex)")
                    if (!PidBitmapParser.hasNextRange(bitmapHex)) {
                        break
                    }
                } else {
                    break
                }
            }

            val allKnown = sensorRepo.getSensors().first()
            val supported = allKnown.filter { discoveredPids.contains(it.pid) }
            log("ECU discovery complete: ${supported.size} supported sensors match known catalog.")
            _sensorScanStatus.value = SensorScanStatus.COMPLETED
            supported
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("Discovery failed: ${e.message}")
            _sensorScanStatus.value = SensorScanStatus.FAILED
            sensorRepo.getSensors().first()
        } finally {
            pollingPaused.set(wasPaused)
        }
    }
}
