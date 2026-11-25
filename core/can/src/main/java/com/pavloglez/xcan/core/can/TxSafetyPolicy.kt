package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.TxContext
import com.pavloglez.xcan.core.model.TxDecision
import com.pavloglez.xcan.core.model.TxDenialCode
import com.pavloglez.xcan.core.model.TxRequest

/**
 * Deterministic 4-gate safety interlock enforced before any active CAN/UDS transmission:
 * 1. Explicit per-session arming
 * 2. Hard-blocked dangerous UDS services (0x28 CommunicationControl, 0x34..0x37 flashing),
 *    inspected for both UDS commands and raw ISO-TP frames targeting diagnostic CAN IDs
 * 3. Verified vehicle standstill (speed == 0 km/h)
 * 4. Rate limit (<= 50 frames/s)
 */
class TxSafetyPolicy(
    private val blockedSids: Set<Int> = DEFAULT_BLOCKED_SIDS,
    private val maxFramesPerSecond: Int = MAX_FRAMES_PER_SECOND
) {

    fun evaluate(request: TxRequest, context: TxContext): TxDecision {
        // Gate 1: Arming
        if (!context.isArmed) {
            return TxDecision.Denied(
                reason = "TX console is disarmed. Arm the session before transmitting.",
                code = TxDenialCode.DISARMED
            )
        }

        // Gate 2: Payload validity & Blocked UDS Services
        when (request) {
            is TxRequest.UdsCommand -> {
                val sid = request.serviceId and 0xFF
                if (sid in blockedSids) {
                    return TxDecision.Denied(
                        reason = "UDS service 0x${sid.toString(16).uppercase()} is hard-blocked by safety policy.",
                        code = TxDenialCode.BLOCKED_SERVICE
                    )
                }
            }
            is TxRequest.RawFrame -> {
                if (request.payload.size > 8) {
                    return TxDecision.Denied(
                        reason = "Classic CAN raw frame payload cannot exceed 8 bytes.",
                        code = TxDenialCode.INVALID_PAYLOAD
                    )
                }
                val embeddedSid = extractSmuggledUdsSid(request)
                if (embeddedSid != null && embeddedSid in blockedSids) {
                    return TxDecision.Denied(
                        reason = "Raw ISO-TP frame contains blocked UDS service 0x${embeddedSid.toString(16).uppercase()}.",
                        code = TxDenialCode.BLOCKED_SERVICE
                    )
                }
            }
        }

        // Gate 3: Vehicle standstill check (0 km/h)
        val speed = context.vehicleSpeedKph
        if (speed == null) {
            return TxDecision.Denied(
                reason = "Vehicle speed could not be verified (010D unavailable). TX blocked for safety.",
                code = TxDenialCode.SPEED_UNKNOWN
            )
        }
        if (speed > 0f) {
            return TxDecision.Denied(
                reason = "Vehicle is moving (${speed.toInt()} km/h). Bring vehicle to a full stop before TX.",
                code = TxDenialCode.VEHICLE_MOVING
            )
        }

        // Gate 4: Rate limit
        if (context.framesInLastSecond >= maxFramesPerSecond) {
            return TxDecision.Denied(
                reason = "TX rate limit exceeded (max $maxFramesPerSecond frames/sec).",
                code = TxDenialCode.RATE_LIMITED
            )
        }

        return TxDecision.Allowed
    }

    private fun extractSmuggledUdsSid(frame: TxRequest.RawFrame): Int? {
        if (!isDiagnosticCanId(frame.targetId, frame.isExtended) || frame.payload.size < 2) {
            return null
        }
        val pci = frame.payload[0].toInt() and 0xFF
        val frameType = (pci ushr 4) and 0x0F
        return when (frameType) {
            0x0 -> frame.payload[1].toInt() and 0xFF // Single Frame: [0x0L, SID, ...]
            0x1 -> if (frame.payload.size >= 3) frame.payload[2].toInt() and 0xFF else null // First Frame: [0x1L, LL, SID, ...]
            else -> null
        }
    }

    private fun isDiagnosticCanId(id: Int, isExtended: Boolean): Boolean {
        return if (!isExtended) {
            id in 0x700..0x7FF
        } else {
            val upper = (id ushr 16) and 0xFFFF
            upper == 0x18DA || upper == 0x18DB
        }
    }

    companion object {
        const val MAX_FRAMES_PER_SECOND = 50
        val DEFAULT_BLOCKED_SIDS: Set<Int> = setOf(
            UdsCodec.SID_COMMUNICATION_CONTROL, // 0x28
            UdsCodec.SID_REQUEST_DOWNLOAD,      // 0x34
            UdsCodec.SID_REQUEST_UPLOAD,        // 0x35
            UdsCodec.SID_TRANSFER_DATA,         // 0x36
            UdsCodec.SID_REQUEST_TRANSFER_EXIT  // 0x37
        )
    }
}
