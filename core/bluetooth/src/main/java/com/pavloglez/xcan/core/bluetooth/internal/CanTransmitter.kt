package com.pavloglez.xcan.core.bluetooth.internal

import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.ElmResponse
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.can.TxSafetyPolicy
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.TxAuditRecord
import com.pavloglez.xcan.core.model.TxContext
import com.pavloglez.xcan.core.model.TxDecision
import com.pavloglez.xcan.core.model.TxRequest
import com.pavloglez.xcan.core.model.TxResult
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Safety-gated CAN / UDS transmitter enforcing all 4 interlocks via [TxSafetyPolicy]:
 * 1. Explicit per-session arming
 * 2. Hard-blocked dangerous UDS services (0x28, 0x34..0x37)
 * 3. Live 010D vehicle speed == 0 km/h verification
 * 4. 50 fps sliding-window rate limit
 * Every allowed AND denied TX attempt emits an immutable [TxAuditRecord].
 */
@Singleton
class CanTransmitter @Inject constructor(
    private val transport: ElmTransport,
    private val udsClient: UdsClient,
    private val busProfileSwitcher: BusProfileSwitcher
) {
    private val policy = TxSafetyPolicy()
    private val recentTxTimestampsMs = ArrayDeque<Long>()

    private val _isArmed = MutableStateFlow(false)
    val isArmed: StateFlow<Boolean> = _isArmed.asStateFlow()

    private val _lastVerifiedSpeedKph = MutableStateFlow<Float?>(null)
    val lastVerifiedSpeedKph: StateFlow<Float?> = _lastVerifiedSpeedKph.asStateFlow()

    private val _auditEvents = MutableSharedFlow<TxAuditRecord>(extraBufferCapacity = 64)
    val auditEvents: Flow<TxAuditRecord> = _auditEvents.asSharedFlow()

    private var lastSpeedCheckMs: Long = 0L

    fun arm(confirmationText: String): Boolean {
        if (confirmationText.trim().equals(ARM_CONFIRMATION_TOKEN, ignoreCase = false)) {
            _isArmed.value = true
            return true
        }
        return false
    }

    fun disarm() {
        _isArmed.value = false
    }

    suspend fun refreshVehicleSpeedKph(nowMs: Long = System.currentTimeMillis()): Float? {
        val resp = transport.execute(BluetoothConstants.CMD_VEHICLE_SPEED, timeoutMs = 1_500L)
        val parsed = parseSpeedResponse(resp)
        _lastVerifiedSpeedKph.value = parsed
        lastSpeedCheckMs = nowMs
        return parsed
    }

    suspend fun transmit(
        request: TxRequest,
        nowMs: Long = System.currentTimeMillis()
    ): TxResult {
        // Refresh vehicle speed if never verified or stale (> 1s)
        val speed = if (nowMs - lastSpeedCheckMs > SPEED_CACHE_TTL_MS || _lastVerifiedSpeedKph.value == null) {
            refreshVehicleSpeedKph(nowMs)
        } else {
            _lastVerifiedSpeedKph.value
        }

        pruneRateWindow(nowMs)
        val context = TxContext(
            isArmed = _isArmed.value,
            vehicleSpeedKph = speed,
            framesInLastSecond = recentTxTimestampsMs.size,
            nowMs = nowMs
        )

        val decision = policy.evaluate(request, context)
        if (decision is TxDecision.Denied) {
            emitAudit(request, nowMs, allowed = false, denialReason = decision.reason, responseSummary = null)
            return TxResult(decision = decision, timestampMs = nowMs)
        }

        recentTxTimestampsMs.addLast(nowMs)

        return when (request) {
            is TxRequest.RawFrame -> transmitRawFrame(request, nowMs)
            is TxRequest.UdsCommand -> transmitUdsCommand(request, nowMs)
        }
    }

    private suspend fun transmitRawFrame(request: TxRequest.RawFrame, nowMs: Long): TxResult {
        val idHex = EcuNode.formatCanId(request.targetId, request.isExtended)
        val payloadHex = request.payload.joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
        }
        val isStn = transport.adapterCapabilities.value?.supportsStpx == true

        val elmResponse = try {
            if (isStn) {
                transport.execute("STPX h:$idHex, d:$payloadHex")
            } else {
                transport.execute(BluetoothConstants.CMD_HEADERS_ON)
                transport.execute(BluetoothConstants.CMD_AUTO_FORMAT_OFF)
                if (request.isExtended) {
                    transport.execute("ATCP${idHex.take(2)}")
                    transport.execute("ATSH${idHex.takeLast(6)}")
                } else {
                    transport.execute("ATSH$idHex")
                }
                transport.execute(payloadHex)
            }
        } finally {
            withContext(NonCancellable) {
                busProfileSwitcher.restoreObdDefaults()
            }
        }

        val lines = when (elmResponse) {
            is ElmResponse.Lines -> elmResponse.lines
            ElmResponse.NoData -> listOf("NO DATA")
            ElmResponse.Timeout -> listOf("TIMEOUT")
            is ElmResponse.Error -> listOf("ERROR: ${elmResponse.token}")
        }
        emitAudit(request, nowMs, allowed = true, denialReason = null, responseSummary = lines.joinToString(" | "))
        return TxResult(decision = TxDecision.Allowed, rawResponseLines = lines, timestampMs = nowMs)
    }

    private suspend fun transmitUdsCommand(request: TxRequest.UdsCommand, nowMs: Long): TxResult {
        val udsResp = udsClient.sendUdsRequest(
            requestId = request.targetId,
            expectedResponseId = request.expectedResponseId,
            isExtended = request.isExtended,
            serviceId = request.serviceId,
            payload = request.payload
        )
        emitAudit(request, nowMs, allowed = true, denialReason = null, responseSummary = udsResp.toString())
        return TxResult(decision = TxDecision.Allowed, udsResponse = udsResp, timestampMs = nowMs)
    }

    private fun parseSpeedResponse(response: ElmResponse): Float? {
        if (response !is ElmResponse.Lines) return null
        for (line in response.lines) {
            val clean = line.replace(" ", "").uppercase()
            val idx = clean.indexOf("410D")
            if (idx != -1 && clean.length >= idx + 6) {
                val speedByte = clean.substring(idx + 4, idx + 6).toIntOrNull(16)
                if (speedByte != null) return speedByte.toFloat()
            }
        }
        return null
    }

    private fun pruneRateWindow(nowMs: Long) {
        while (recentTxTimestampsMs.isNotEmpty() && nowMs - recentTxTimestampsMs.first() >= 1_000L) {
            recentTxTimestampsMs.removeFirst()
        }
    }

    private fun emitAudit(
        request: TxRequest,
        nowMs: Long,
        allowed: Boolean,
        denialReason: String?,
        responseSummary: String?
    ) {
        val (sid, payload) = when (request) {
            is TxRequest.RawFrame -> null to request.payload
            is TxRequest.UdsCommand -> request.serviceId to request.payload
        }
        val payloadHex = payload.joinToString(" ") { b ->
            (b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
        }
        _auditEvents.tryEmit(
            TxAuditRecord(
                timestampMs = nowMs,
                targetId = request.targetId,
                isExtended = request.isExtended,
                serviceId = sid,
                payloadHex = payloadHex,
                allowed = allowed,
                denialReason = denialReason,
                responseSummary = responseSummary
            )
        )
    }

    companion object {
        const val ARM_CONFIRMATION_TOKEN = "ARM"
        private const val SPEED_CACHE_TTL_MS = 1_000L
    }
}
