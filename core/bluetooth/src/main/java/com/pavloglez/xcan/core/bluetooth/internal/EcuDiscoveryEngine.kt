package com.pavloglez.xcan.core.bluetooth.internal

import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.ElmResponse
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.can.CanFrameParser
import com.pavloglez.xcan.core.can.CanLineParseResult
import com.pavloglez.xcan.core.can.UdsCodec
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.DiscoveryEvent
import com.pavloglez.xcan.core.model.DiscoveryOptions
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.UdsResponse
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Discovers ECUs on the active CAN bus via:
 * 1. Functional OBD-II broadcast sweep (7DF -> 7E8..7EF, or 18DB33F1 -> 18DAF1xx)
 * 2. Optional deep physical UDS TesterPresent (0x3E 00) sweep across 11-bit / 29-bit ranges
 * 3. Per-ECU UDS fingerprinting (VIN F190, Part# F187, SW F195/F189, DTCs 19 02 FF)
 */
@Singleton
class EcuDiscoveryEngine @Inject constructor(
    private val transport: ElmTransport,
    private val busProfileSwitcher: BusProfileSwitcher,
    private val udsClient: UdsClient
) {
    fun discover(options: DiscoveryOptions): Flow<DiscoveryEvent> = flow {
        val switchResult = busProfileSwitcher.applyProfile(options.busProfile)
        if (switchResult.isFailure) {
            emit(DiscoveryEvent.Failed(switchResult.exceptionOrNull()?.message ?: "Bus switch failed"))
            return@flow
        }

        val discoveredMap = LinkedHashMap<Int, EcuNode>()
        try {
            // Prepare adapter for header-visible discovery
            transport.execute(BluetoothConstants.CMD_HEADERS_ON)
            transport.execute(BluetoothConstants.CMD_SPACES_OFF)
            transport.execute(BluetoothConstants.CMD_DLC_OFF)
            transport.execute(BluetoothConstants.CMD_AUTO_FORMAT_ON)

            val isExtended = resolveIsExtended(options.busProfile)
            val totalSteps = calculateTotalSteps(options, isExtended)
            var checked = 0

            // Phase A: Functional broadcast sweep
            val broadcastReqId = if (isExtended) 0x18DB33F1 else 0x7DF
            emit(DiscoveryEvent.Progress(checked, totalSteps, EcuNode.formatCanId(broadcastReqId, isExtended)))
            configureBroadcastHeader(isExtended)

            val funcResp = transport.execute(BluetoothConstants.CMD_PID_DISCOVERY_01_20, timeoutMs = 2_000L)
            checked++
            if (funcResp is ElmResponse.Lines) {
                var ts = 1_000L
                for (line in funcResp.lines) {
                    val parsed = CanFrameParser.parseLine(line, ts, expectExtended = isExtended)
                    ts += 1_000L
                    if (parsed is CanLineParseResult.Frame) {
                        val respId = parsed.frame.id
                        val reqId = inferRequestId(respId, isExtended)
                        if (respId !in discoveredMap) {
                            val node = EcuNode(
                                requestId = reqId,
                                responseId = respId,
                                isExtended = isExtended,
                                busProfile = options.busProfile,
                                name = knownEcuName(respId, isExtended)
                            )
                            discoveredMap[respId] = node
                            emit(DiscoveryEvent.Found(node))
                        }
                    }
                }
            }

            // Phase B: Optional deep physical UDS TesterPresent sweep
            if (options.deepPhysicalSweep) {
                transport.execute(BluetoothConstants.CMD_FAST_SWEEP_TIMEOUT)
                val candidates = buildPhysicalCandidates(options, isExtended)
                for ((reqId, expectedRespId) in candidates) {
                    currentCoroutineContext().ensureActive()
                    checked++
                    if (expectedRespId in discoveredMap) continue

                    val reqHex = EcuNode.formatCanId(reqId, isExtended)
                    val respHex = EcuNode.formatCanId(expectedRespId, isExtended)
                    emit(DiscoveryEvent.Progress(checked, totalSteps, reqHex))

                    if (isExtended) {
                        transport.execute("ATCP${reqHex.take(2)}", 500L)
                        transport.execute("ATSH${reqHex.takeLast(6)}", 500L)
                    } else {
                        transport.execute("ATSH$reqHex", 500L)
                    }
                    transport.execute("ATCRA$respHex", 500L)

                    val reply = transport.execute(UdsCodec.encodeTesterPresent(), timeoutMs = 400L)
                    if (reply is ElmResponse.Lines) {
                        val validFrame = reply.lines.any { line ->
                            val parsed = CanFrameParser.parseLine(line, 1_000L, expectExtended = isExtended)
                            parsed is CanLineParseResult.Frame && parsed.frame.id == expectedRespId
                        }
                        if (validFrame) {
                            val node = EcuNode(
                                requestId = reqId,
                                responseId = expectedRespId,
                                isExtended = isExtended,
                                busProfile = options.busProfile,
                                name = knownEcuName(expectedRespId, isExtended)
                            )
                            discoveredMap[expectedRespId] = node
                            emit(DiscoveryEvent.Found(node))
                        }
                    }
                }
                transport.execute(BluetoothConstants.CMD_DEFAULT_TIMEOUT)
            }

            // Phase C: UDS Fingerprinting & per-ECU DTC count
            if (options.queryIdentityDids || options.queryUdsDtcs) {
                for (respId in discoveredMap.keys.toList()) {
                    currentCoroutineContext().ensureActive()
                    val baseNode = discoveredMap[respId] ?: continue
                    val enriched = fingerprintEcu(baseNode, options)
                    discoveredMap[respId] = enriched
                    emit(DiscoveryEvent.Found(enriched))
                }
            }

            emit(DiscoveryEvent.Done(discoveredMap.values.toList(), options.busProfile))
        } finally {
            withContext(NonCancellable) {
                busProfileSwitcher.restoreObdDefaults()
            }
        }
    }

    private suspend fun fingerprintEcu(node: EcuNode, options: DiscoveryOptions): EcuNode {
        val reqHex = node.requestIdHex()
        val respHex = node.responseIdHex()
        udsClient.configureTarget(reqHex, respHex, node.isExtended)

        var vin = node.vin
        var partNumber = node.partNumber
        var swVersion = node.softwareVersion
        var dtcs: List<DiagnosticTroubleCode> = node.dtcs

        if (options.queryIdentityDids) {
            vin = readDidString(node, UdsCodec.DID_VIN) ?: vin
            partNumber = readDidString(node, UdsCodec.DID_PART_NUMBER) ?: partNumber
            swVersion = readDidString(node, UdsCodec.DID_SYSTEM_SUPPLIER_SW)
                ?: readDidString(node, UdsCodec.DID_ECU_SW_NUMBER)
                ?: swVersion
        }

        if (options.queryUdsDtcs) {
            val dtcResp = udsClient.sendOnConfiguredTarget(
                expectedResponseId = node.responseId,
                isExtended = node.isExtended,
                serviceId = UdsCodec.SID_READ_DTC_INFO,
                payload = listOf(0x02.toByte(), 0xFF.toByte())
            )
            if (dtcResp is UdsResponse.Positive) {
                dtcs = UdsCodec.decodeUdsDtcReport(dtcResp.payload)
            }
        }

        return node.copy(
            vin = vin,
            partNumber = partNumber,
            softwareVersion = swVersion,
            dtcCount = dtcs.size,
            dtcs = dtcs
        )
    }

    private suspend fun readDidString(node: EcuNode, did: Int): String? {
        val payload = listOf(((did ushr 8) and 0xFF).toByte(), (did and 0xFF).toByte())
        val resp = udsClient.sendOnConfiguredTarget(
            expectedResponseId = node.responseId,
            isExtended = node.isExtended,
            serviceId = UdsCodec.SID_READ_DATA_BY_ID,
            payload = payload
        )
        if (resp !is UdsResponse.Positive) return null
        val didBytes = UdsCodec.extractDidValue(resp.payload, did) ?: return null
        return UdsCodec.decodeDidAsDisplayString(didBytes).takeIf { it.isNotBlank() }
    }

    private suspend fun resolveIsExtended(profile: CanBusProfile): Boolean {
        if (profile != CanBusProfile.AUTO) return profile.isExtended
        val dpn = transport.execute(BluetoothConstants.CMD_DESCRIBE_PROTOCOL_NUM)
        if (dpn is ElmResponse.Lines) {
            val code = dpn.lines.firstOrNull()?.uppercase().orEmpty()
            // ELM protocol numbers: 7 = 29-bit 500k, 9 = 29-bit 250k (may be prefixed with 'A' for auto)
            if (code.endsWith("7") || code.endsWith("9")) return true
        }
        return false
    }

    private suspend fun configureBroadcastHeader(isExtended: Boolean) {
        transport.execute(BluetoothConstants.CMD_CLEAR_CAN_FILTER)
        if (isExtended) {
            transport.execute("ATCP18")
            transport.execute("ATSHDB33F1")
        } else {
            transport.execute(BluetoothConstants.CMD_DEFAULT_HEADER_OBD)
        }
    }

    private fun buildPhysicalCandidates(options: DiscoveryOptions, isExtended: Boolean): List<Pair<Int, Int>> {
        return if (!isExtended) {
            val start = options.physicalRangeStart.coerceIn(0x700, 0x7F7)
            val end = options.physicalRangeEnd.coerceIn(start, 0x7F7)
            (start..end).map { req -> req to (req + 8) }
        } else {
            // Standard ISO 15765-4 29-bit physical addressing: 18DA<TA>F1 -> 18DAF1<TA>
            (0x00..0xFF).map { targetAddr ->
                val req = 0x18DA00F1 or (targetAddr shl 8)
                val resp = 0x18DAF100 or targetAddr
                req to resp
            }
        }
    }

    private fun calculateTotalSteps(options: DiscoveryOptions, isExtended: Boolean): Int {
        val sweepCount = if (!options.deepPhysicalSweep) {
            0
        } else if (isExtended) {
            256
        } else {
            (options.physicalRangeEnd - options.physicalRangeStart + 1).coerceAtLeast(0)
        }
        return 1 + sweepCount
    }

    private fun inferRequestId(responseId: Int, isExtended: Boolean): Int {
        return if (!isExtended) {
            (responseId - 8).coerceAtLeast(0)
        } else {
            val sourceAddr = responseId and 0xFF
            0x18DA00F1 or (sourceAddr shl 8)
        }
    }

    private fun knownEcuName(responseId: Int, isExtended: Boolean): String {
        if (isExtended) {
            return when (responseId and 0xFF) {
                0x10, 0x00 -> "Engine Control Module (ECM)"
                0x18 -> "Transmission Control Module (TCM)"
                0x28 -> "ABS / Brake Controller"
                else -> "Extended ECU 0x${EcuNode.formatCanId(responseId, true)}"
            }
        }
        return when (responseId) {
            0x7E8 -> "Engine Control Module (ECM)"
            0x7E9 -> "Transmission Control Module (TCM)"
            0x7EA -> "Hybrid / Auxiliary Powertrain"
            0x7EB -> "Battery Management / Secondary ECU"
            0x768 -> "ABS / Stability Control"
            0x728 -> "Instrument Cluster (IPC)"
            0x738 -> "Body Control Module (BCM)"
            0x748 -> "SRS Airbag Controller"
            else -> "ECU 0x${EcuNode.formatCanId(responseId, false)}"
        }
    }
}
