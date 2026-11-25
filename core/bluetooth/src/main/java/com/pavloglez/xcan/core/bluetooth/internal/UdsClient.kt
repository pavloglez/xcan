package com.pavloglez.xcan.core.bluetooth.internal

import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.ElmResponse
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.can.CanFrameParser
import com.pavloglez.xcan.core.can.CanLineParseResult
import com.pavloglez.xcan.core.can.IsoTpReassembler
import com.pavloglez.xcan.core.can.UdsCodec
import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.UdsResponse
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Executes ISO-TP + UDS (ISO 14229-1) transactions against a targeted ECU,
 * handling multi-frame reassembly and 0x78 ResponsePending extensions.
 */
@Singleton
class UdsClient @Inject constructor(
    private val transport: ElmTransport
) {
    suspend fun sendUdsRequest(
        requestId: Int,
        expectedResponseId: Int,
        isExtended: Boolean,
        serviceId: Int,
        payload: List<Byte>,
        timeoutMs: Long = BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS,
        restoreDefaultsAfter: Boolean = true
    ): UdsResponse {
        val reqHex = EcuNode.formatCanId(requestId, isExtended)
        val respHex = EcuNode.formatCanId(expectedResponseId, isExtended)
        val commandHex = UdsCodec.encodeRawService(serviceId, payload)

        return try {
            configureTarget(reqHex, respHex, isExtended)
            val response = transport.execute(commandHex, timeoutMs)
            decodeTransportResponse(response, expectedResponseId, isExtended, serviceId)
        } finally {
            if (restoreDefaultsAfter) {
                withContext(NonCancellable) {
                    transport.execute(BluetoothConstants.CMD_CLEAR_CAN_FILTER, 1_000L)
                    transport.execute(BluetoothConstants.CMD_DEFAULT_HEADER_OBD, 1_000L)
                }
            }
        }
    }

    /**
     * Configures ELM/STN addressing for a specific ECU without restoring afterward
     * (used during batched multi-DID polling or ECU fingerprinting).
     */
    suspend fun configureTarget(reqHex: String, respHex: String, isExtended: Boolean) {
        transport.execute(BluetoothConstants.CMD_HEADERS_ON)
        transport.execute(BluetoothConstants.CMD_SPACES_OFF)
        transport.execute(BluetoothConstants.CMD_DLC_OFF)
        transport.execute(BluetoothConstants.CMD_AUTO_FORMAT_ON)
        if (isExtended) {
            transport.execute("ATCP${reqHex.take(2)}")
            transport.execute("ATSH${reqHex.takeLast(6)}")
        } else {
            transport.execute("ATSH$reqHex")
        }
        transport.execute("ATCRA$respHex")
        // Configure ISO-TP Flow Control for multi-frame responses
        if (!isExtended) {
            transport.execute("ATFCSH$reqHex")
            transport.execute("ATFCSD300000")
            transport.execute("ATFCSM1")
        }
    }

    suspend fun sendOnConfiguredTarget(
        expectedResponseId: Int,
        isExtended: Boolean,
        serviceId: Int,
        payload: List<Byte>,
        timeoutMs: Long = BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS
    ): UdsResponse {
        val commandHex = UdsCodec.encodeRawService(serviceId, payload)
        val response = transport.execute(commandHex, timeoutMs)
        return decodeTransportResponse(response, expectedResponseId, isExtended, serviceId)
    }

    private fun decodeTransportResponse(
        response: ElmResponse,
        expectedResponseId: Int,
        isExtended: Boolean,
        serviceId: Int
    ): UdsResponse {
        val lines = when (response) {
            is ElmResponse.Lines -> response.lines
            ElmResponse.NoData -> return UdsResponse.Error("NO DATA from ECU")
            ElmResponse.Timeout -> return UdsResponse.Error("ECU response timed out")
            is ElmResponse.Error -> return UdsResponse.Error("Adapter error: ${response.token}")
        }

        val reassembler = IsoTpReassembler()
        var nowUs = 1_000L
        var lastUds: UdsResponse? = null

        for (line in lines) {
            val parsed = CanFrameParser.parseLine(line, nowUs, expectExtended = isExtended)
            nowUs += 1_000L
            if (parsed !is CanLineParseResult.Frame) continue
            val frame: CanFrame = parsed.frame
            if (frame.id != expectedResponseId) continue

            val msg = reassembler.onFrame(frame) ?: continue
            val decoded = UdsCodec.decodeResponse(msg.payload, expectedRequestSid = serviceId)
            // If ECU sent 0x78 ResponsePending followed by the actual response in later lines, keep going!
            if (UdsCodec.isResponsePending(decoded)) {
                lastUds = decoded
                continue
            }
            return decoded
        }

        return lastUds ?: UdsResponse.Error("Unable to decode UDS response from frames")
    }
}
