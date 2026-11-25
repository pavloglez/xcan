package com.pavloglez.xcan.core.bluetooth.internal

import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.ElmResponse
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.can.CanBusLoadCalculator
import com.pavloglez.xcan.core.can.CanFrameParser
import com.pavloglez.xcan.core.can.CanLineParseResult
import com.pavloglez.xcan.core.can.CanShard
import com.pavloglez.xcan.core.can.CanShardPlanner
import com.pavloglez.xcan.core.can.UdsCodec
import com.pavloglez.xcan.core.model.CanFilter
import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.MonitorConfig
import com.pavloglez.xcan.core.model.MonitorMode
import com.pavloglez.xcan.core.model.MonitorStats
import com.pavloglez.xcan.core.model.MonitorWarning
import com.pavloglez.xcan.core.model.UdsDidReading
import com.pavloglez.xcan.core.model.UdsResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages live CAN bus capture across three modes:
 * 1. [MonitorMode.RAW_SNIFF]: Wire-packed ATMA (ELM) / STMA (STN) with hardware filters,
 *    overflow detection/recovery, and automatic Filtered Diagnostic Gateway detection.
 * 2. [MonitorMode.SHARDED_SWEEP]: Rotates 8 hardware acceptance masks every [MonitorConfig.shardWindowMs]
 *    so cheap ELM327 BLE clones can map the entire bus without BUFFER FULL drops.
 * 3. [MonitorMode.GATEWAY_UDS_POLL]: Active UDS 0x22 DID polling routed through post-2018 gateways.
 */
@Singleton
class CanMonitorSession @Inject constructor(
    private val transport: ElmTransport,
    private val busProfileSwitcher: BusProfileSwitcher,
    private val udsClient: UdsClient,
    private val dispatcherProvider: DispatcherProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private var monitorJob: Job? = null

    private val _frames = MutableSharedFlow<CanFrame>(
        extraBufferCapacity = BluetoothConstants.CAN_FRAME_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val frames: Flow<CanFrame> = _frames.asSharedFlow()

    private val _didReadings = MutableSharedFlow<UdsDidReading>(extraBufferCapacity = 128)
    val didReadings: Flow<UdsDidReading> = _didReadings.asSharedFlow()

    private val _warnings = MutableSharedFlow<MonitorWarning>(extraBufferCapacity = 32)
    val warnings: Flow<MonitorWarning> = _warnings.asSharedFlow()

    private val _stats = MutableStateFlow(MonitorStats())
    val stats: StateFlow<MonitorStats> = _stats.asStateFlow()

    private val _gatewayStatus = MutableStateFlow(GatewayStatus.UNKNOWN)
    val gatewayStatus: StateFlow<GatewayStatus> = _gatewayStatus.asStateFlow()

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring: StateFlow<Boolean> = _isMonitoring.asStateFlow()

    fun start(config: MonitorConfig) {
        stop()
        _stats.value = MonitorStats()
        _isMonitoring.value = true

        monitorJob = scope.launch {
            val switched = busProfileSwitcher.applyProfile(config.busProfile)
            if (switched.isFailure) {
                _warnings.tryEmit(
                    MonitorWarning.BusError(switched.exceptionOrNull()?.message ?: "Bus switch failed")
                )
                _isMonitoring.value = false
                return@launch
            }

            try {
                when (config.mode) {
                    MonitorMode.RAW_SNIFF -> runRawSniffLoop(config)
                    MonitorMode.SHARDED_SWEEP -> runShardedSweepLoop(config)
                    MonitorMode.GATEWAY_UDS_POLL -> runGatewayUdsPollLoop(config)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _warnings.tryEmit(MonitorWarning.BusError(e.message ?: "Monitor error"))
            } finally {
                withContext(NonCancellable) {
                    busProfileSwitcher.restoreObdDefaults()
                    _isMonitoring.value = false
                }
            }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
        _isMonitoring.value = false
    }

    private suspend fun runRawSniffLoop(config: MonitorConfig) {
        val isStn = transport.adapterCapabilities.value?.supportsStma == true
        val monitorCmd = if (isStn) BluetoothConstants.CMD_MONITOR_ALL_STN else BluetoothConstants.CMD_MONITOR_ALL_ELM
        val filterLabel = config.hardwareFilter?.let {
            "0x${EcuNode.formatCanId(it.filterId, it.isExtended)} / 0x${EcuNode.formatCanId(it.mask, it.isExtended)}"
        } ?: "ALL"

        var totalFrames = 0L
        var droppedFrames = 0L
        var overflowCount = 0
        var gatewayChecked = false
        var windowFrames = 0
        var windowStartMs = System.currentTimeMillis()

        while (scope.isActive) {
            val setupCmds = buildMonitorSetupCommands(isStn, config.hardwareFilter)
            var sawOverflow = false
            var sawAnyFrameInPass = false

            val streamJob = scope.launch {
                transport.stream(setupCmds, monitorCmd).collect { line ->
                    val nowMs = System.currentTimeMillis()
                    val nowUs = nowMs * 1_000L
                    when (val parsed = CanFrameParser.parseLine(line, nowUs, expectExtended = config.busProfile.isExtended)) {
                        is CanLineParseResult.Frame -> {
                            sawAnyFrameInPass = true
                            totalFrames++
                            windowFrames++
                            if (_gatewayStatus.value != GatewayStatus.OPEN_BUS) {
                                _gatewayStatus.value = GatewayStatus.OPEN_BUS
                            }
                            if (!_frames.tryEmit(parsed.frame)) {
                                droppedFrames++
                            }
                            val elapsedMs = nowMs - windowStartMs
                            if (elapsedMs >= 500L) {
                                val fps = (windowFrames * 1000f) / elapsedMs.coerceAtLeast(1L)
                                val load = CanBusLoadCalculator.estimateBusLoadPercent(
                                    framesPerSecond = fps,
                                    baudRateKbps = config.busProfile.baudRateKbps,
                                    isExtended = config.busProfile.isExtended
                                )
                                val peakLoad = maxOf(_stats.value.peakBusLoadPercent, load)
                                _stats.value = MonitorStats(
                                    framesPerSecond = fps,
                                    totalFrames = totalFrames,
                                    droppedFrames = droppedFrames,
                                    overflowCount = overflowCount,
                                    activeShardIndex = 0,
                                    totalShards = 1,
                                    activeFilterLabel = filterLabel,
                                    busLoadPercent = load,
                                    peakBusLoadPercent = peakLoad
                                )
                                windowFrames = 0
                                windowStartMs = nowMs
                            }
                        }
                        CanLineParseResult.Overflow -> {
                            sawOverflow = true
                            overflowCount++
                            _stats.value = _stats.value.copy(overflowCount = overflowCount)
                            _warnings.tryEmit(MonitorWarning.BufferOverflow(overflowCount))
                        }
                        is CanLineParseResult.BusError -> {
                            _warnings.tryEmit(MonitorWarning.BusError(parsed.token))
                        }
                        CanLineParseResult.Ignored -> Unit
                    }
                }
            }

            // Gateway auto-detection: if passive ATMA is completely silent for 1.5s on unfiltered bus, probe 7DF
            if (!gatewayChecked && config.hardwareFilter == null) {
                delay(BluetoothConstants.GATEWAY_PROBE_WINDOW_MS)
                gatewayChecked = true
                if (!sawAnyFrameInPass && streamJob.isActive) {
                    streamJob.cancel()
                    streamJob.join()
                    val isGateway = probeForDiagnosticGateway()
                    if (isGateway) {
                        _gatewayStatus.value = GatewayStatus.FILTERED_GATEWAY
                        _warnings.tryEmit(MonitorWarning.FilteredGatewayDetected)
                        return
                    }
                    // Otherwise keep listening
                    continue
                }
            }

            streamJob.join()
            if (!sawOverflow || !config.autoRestartOnOverflow) {
                break
            }
            delay(150L)
        }
    }

    private suspend fun runShardedSweepLoop(config: MonitorConfig) {
        val isStn = transport.adapterCapabilities.value?.supportsStma == true
        val monitorCmd = if (isStn) BluetoothConstants.CMD_MONITOR_ALL_STN else BluetoothConstants.CMD_MONITOR_ALL_ELM
        val shards: List<CanShard> = CanShardPlanner.plan(config.busProfile.isExtended)

        var totalFrames = 0L
        var droppedFrames = 0L
        var overflowCount = 0
        var shardCursor = 0

        while (scope.isActive) {
            val shard = shards[shardCursor % shards.size]
            shardCursor++

            val setupCmds = buildMonitorSetupCommands(isStn, shard.filter)
            var sliceFrames = 0
            val sliceStartMs = System.currentTimeMillis()

            _stats.value = _stats.value.copy(
                activeShardIndex = shard.index,
                totalShards = shard.total,
                activeFilterLabel = shard.label
            )

            withTimeoutOrNull(config.shardWindowMs) {
                transport.stream(setupCmds, monitorCmd).collect { line ->
                    val nowUs = System.currentTimeMillis() * 1_000L
                    when (val parsed = CanFrameParser.parseLine(line, nowUs, expectExtended = config.busProfile.isExtended)) {
                        is CanLineParseResult.Frame -> {
                            totalFrames++
                            sliceFrames++
                            if (_gatewayStatus.value != GatewayStatus.OPEN_BUS) {
                                _gatewayStatus.value = GatewayStatus.OPEN_BUS
                            }
                            if (!_frames.tryEmit(parsed.frame)) {
                                droppedFrames++
                            }
                        }
                        CanLineParseResult.Overflow -> {
                            overflowCount++
                            _warnings.tryEmit(MonitorWarning.BufferOverflow(overflowCount))
                        }
                        is CanLineParseResult.BusError -> {
                            _warnings.tryEmit(MonitorWarning.BusError(parsed.token))
                        }
                        CanLineParseResult.Ignored -> Unit
                    }
                }
            }

            val elapsedMs = (System.currentTimeMillis() - sliceStartMs).coerceAtLeast(1L)
            val sliceFps = (sliceFrames * 1000f) / elapsedMs
            val sliceLoad = CanBusLoadCalculator.estimateBusLoadPercent(
                framesPerSecond = sliceFps,
                baudRateKbps = config.busProfile.baudRateKbps,
                isExtended = config.busProfile.isExtended
            )
            _stats.value = MonitorStats(
                framesPerSecond = sliceFps,
                totalFrames = totalFrames,
                droppedFrames = droppedFrames,
                overflowCount = overflowCount,
                activeShardIndex = shard.index,
                totalShards = shard.total,
                activeFilterLabel = shard.label,
                busLoadPercent = sliceLoad,
                peakBusLoadPercent = maxOf(_stats.value.peakBusLoadPercent, sliceLoad)
            )
        }
    }

    private suspend fun runGatewayUdsPollLoop(config: MonitorConfig) {
        val targetEcu = config.udsTargetEcu ?: EcuNode(
            requestId = 0x7E0,
            responseId = 0x7E8,
            isExtended = config.busProfile.isExtended,
            busProfile = config.busProfile,
            name = "Engine Control Module (ECM)"
        )
        val dids = config.udsDidsToPoll.ifEmpty { listOf(UdsCodec.DID_VIN, UdsCodec.DID_PART_NUMBER) }
        udsClient.configureTarget(targetEcu.requestIdHex(), targetEcu.responseIdHex(), targetEcu.isExtended)

        var totalFrames = 0L
        var didIndex = 0
        val startMs = System.currentTimeMillis()

        while (scope.isActive) {
            val did = dids[didIndex % dids.size]
            didIndex++

            val payload = listOf(((did ushr 8) and 0xFF).toByte(), (did and 0xFF).toByte())
            val resp = udsClient.sendOnConfiguredTarget(
                expectedResponseId = targetEcu.responseId,
                isExtended = targetEcu.isExtended,
                serviceId = UdsCodec.SID_READ_DATA_BY_ID,
                payload = payload
            )

            val nowMs = System.currentTimeMillis()
            if (resp is UdsResponse.Positive) {
                val valueBytes = UdsCodec.extractDidValue(resp.payload, did)
                if (valueBytes != null) {
                    totalFrames++
                    _didReadings.tryEmit(
                        UdsDidReading(
                            ecuResponseId = targetEcu.responseId,
                            did = did,
                            rawBytes = valueBytes,
                            decodedText = UdsCodec.decodeDidAsDisplayString(valueBytes),
                            timestampMs = nowMs
                        )
                    )
                    // Also emit into frame stream so rolling ID table & recording capture UDS data
                    _frames.tryEmit(
                        CanFrame(
                            timestampUs = nowMs * 1_000L,
                            id = targetEcu.responseId,
                            isExtended = targetEcu.isExtended,
                            data = valueBytes.take(8)
                        )
                    )
                }
            }

            val elapsedSec = ((nowMs - startMs).coerceAtLeast(1L)) / 1000f
            _stats.value = MonitorStats(
                framesPerSecond = totalFrames / elapsedSec,
                totalFrames = totalFrames,
                droppedFrames = 0L,
                overflowCount = 0,
                activeShardIndex = 0,
                totalShards = 1,
                activeFilterLabel = "UDS ${targetEcu.responseIdHex()}"
            )
            delay(250L)
        }
    }

    /**
     * Tests whether the OBD port sits behind a filtered diagnostic gateway:
     * passive ATMA yielded zero broadcast traffic, yet directed functional OBD (0100) responds.
     */
    private suspend fun probeForDiagnosticGateway(): Boolean {
        transport.execute(BluetoothConstants.CMD_CLEAR_CAN_FILTER, 1_000L)
        transport.execute(BluetoothConstants.CMD_AUTO_FORMAT_ON, 1_000L)
        transport.execute(BluetoothConstants.CMD_DEFAULT_HEADER_OBD, 1_000L)
        val probe = transport.execute(BluetoothConstants.CMD_PID_DISCOVERY_01_20, timeoutMs = 1_500L)
        return probe is ElmResponse.Lines && probe.lines.any { it.contains("4100", ignoreCase = true) }
    }

    private fun buildMonitorSetupCommands(isStn: Boolean, filter: CanFilter?): List<String> {
        val cmds = mutableListOf(
            BluetoothConstants.CMD_HEADERS_ON,
            BluetoothConstants.CMD_SPACES_OFF,
            BluetoothConstants.CMD_LINEFEEDS_OFF,
            BluetoothConstants.CMD_DLC_OFF,
            BluetoothConstants.CMD_AUTO_FORMAT_OFF,
            BluetoothConstants.CMD_ALLOW_LONG,
            BluetoothConstants.CMD_CLEAR_CAN_FILTER
        )
        if (isStn) {
            cmds.add(BluetoothConstants.CMD_STN_CLEAR_FILTERS)
        }
        if (filter != null) {
            val idHex = EcuNode.formatCanId(filter.filterId, filter.isExtended)
            val maskHex = EcuNode.formatCanId(filter.mask, filter.isExtended)
            if (isStn) {
                cmds.add("STFAP$idHex,$maskHex")
            } else {
                cmds.add("ATCF$idHex")
                cmds.add("ATCM$maskHex")
            }
        }
        return cmds
    }
}
