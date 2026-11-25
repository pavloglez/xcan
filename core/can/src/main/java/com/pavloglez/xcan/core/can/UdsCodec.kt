package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.DtcType
import com.pavloglez.xcan.core.model.UdsResponse

/**
 * ISO 14229-1 Unified Diagnostic Services (UDS) encoder and decoder.
 */
object UdsCodec {

    // Allowed UDS Service IDs
    const val SID_DIAGNOSTIC_SESSION_CONTROL = 0x10
    const val SID_ECU_RESET = 0x11
    const val SID_CLEAR_DTC = 0x14
    const val SID_READ_DTC_INFO = 0x19
    const val SID_READ_DATA_BY_ID = 0x22
    const val SID_SECURITY_ACCESS = 0x27
    const val SID_WRITE_DATA_BY_ID = 0x2E
    const val SID_ROUTINE_CONTROL = 0x31
    const val SID_TESTER_PRESENT = 0x3E

    // Blocked dangerous UDS Service IDs
    const val SID_COMMUNICATION_CONTROL = 0x28
    const val SID_REQUEST_DOWNLOAD = 0x34
    const val SID_REQUEST_UPLOAD = 0x35
    const val SID_TRANSFER_DATA = 0x36
    const val SID_REQUEST_TRANSFER_EXIT = 0x37

    const val SID_NEGATIVE_RESPONSE = 0x7F
    const val NRC_RESPONSE_PENDING = 0x78

    // Common Standard Identification DIDs
    const val DID_VIN = 0xF190
    const val DID_PART_NUMBER = 0xF187
    const val DID_ECU_SW_NUMBER = 0xF189
    const val DID_SYSTEM_SUPPLIER_SW = 0xF195
    const val DID_ACTIVE_DIAG_SESSION = 0xF186

    fun encodeTesterPresent(suppressPositiveResponse: Boolean = false): String =
        if (suppressPositiveResponse) "3E80" else "3E00"

    fun encodeDiagnosticSessionControl(sessionType: Int): String =
        formatBytes(listOf(SID_DIAGNOSTIC_SESSION_CONTROL, sessionType and 0xFF))

    fun encodeReadDataByIdentifier(did: Int): String =
        formatBytes(listOf(SID_READ_DATA_BY_ID, (did ushr 8) and 0xFF, did and 0xFF))

    fun encodeWriteDataByIdentifier(did: Int, valueBytes: List<Byte>): String {
        val header = listOf(SID_WRITE_DATA_BY_ID, (did ushr 8) and 0xFF, did and 0xFF)
        return formatBytes(header) + valueBytes.joinToString("") { byteToHex(it) }
    }

    fun encodeReadDtcByStatusMask(statusMask: Int = 0xFF): String =
        formatBytes(listOf(SID_READ_DTC_INFO, 0x02, statusMask and 0xFF))

    fun encodeClearDiagnosticInfo(groupOfDtc: Int = 0xFFFFFF): String =
        formatBytes(
            listOf(
                SID_CLEAR_DTC,
                (groupOfDtc ushr 16) and 0xFF,
                (groupOfDtc ushr 8) and 0xFF,
                groupOfDtc and 0xFF
            )
        )

    fun encodeRawService(serviceId: Int, payload: List<Byte>): String =
        byteToHex(serviceId.toByte()) + payload.joinToString("") { byteToHex(it) }

    fun decodeResponse(payload: List<Byte>, expectedRequestSid: Int? = null): UdsResponse {
        if (payload.isEmpty()) return UdsResponse.Error("Empty UDS payload")

        val first = payload[0].toInt() and 0xFF
        if (first == SID_NEGATIVE_RESPONSE) {
            if (payload.size < 3) return UdsResponse.Error("Malformed negative response")
            val reqSid = payload[1].toInt() and 0xFF
            val nrc = payload[2].toInt() and 0xFF
            return UdsResponse.Negative(
                requestedServiceId = reqSid,
                nrc = nrc,
                nrcName = describeNrc(nrc)
            )
        }

        val positiveSid = first - 0x40
        if (positiveSid < 0) {
            return UdsResponse.Error("Unexpected UDS response byte 0x${byteToHex(payload[0])}")
        }
        if (expectedRequestSid != null && positiveSid != expectedRequestSid) {
            return UdsResponse.Error(
                "SID mismatch: expected 0x${byteToHex((expectedRequestSid + 0x40).toByte())} got 0x${byteToHex(payload[0])}"
            )
        }
        return UdsResponse.Positive(
            serviceId = positiveSid,
            payload = payload.drop(1)
        )
    }

    fun isResponsePending(response: UdsResponse): Boolean =
        response is UdsResponse.Negative && response.nrc == NRC_RESPONSE_PENDING

    /**
     * Extracts the data bytes from a positive 0x62 (ReadDataByIdentifier) payload
     * after validating the echoed 2-byte DID.
     */
    fun extractDidValue(positivePayload: List<Byte>, expectedDid: Int): List<Byte>? {
        if (positivePayload.size < 2) return null
        val echoedDid = ((positivePayload[0].toInt() and 0xFF) shl 8) or (positivePayload[1].toInt() and 0xFF)
        if (echoedDid != expectedDid) return null
        return positivePayload.drop(2)
    }

    fun decodeDidAsDisplayString(bytes: List<Byte>): String {
        if (bytes.isEmpty()) return ""
        val trimmed = bytes.dropWhile { it.toInt() == 0 }.dropLastWhile { it.toInt() == 0 }
        if (trimmed.isEmpty()) return bytes.joinToString(" ") { byteToHex(it) }
        val isPrintableAscii = trimmed.all { b ->
            val v = b.toInt() and 0xFF
            v in 0x20..0x7E
        }
        return if (isPrintableAscii) {
            String(trimmed.toByteArray(), Charsets.US_ASCII).trim()
        } else {
            bytes.joinToString(" ") { byteToHex(it) }
        }
    }

    /**
     * Decodes UDS 0x19 02 (ReportDTCByStatusMask) positive payload:
     * byte 0 = sub-function (0x02)
     * byte 1 = DTCStatusAvailabilityMask
     * bytes 2..N = repeating 4-byte tuples [DTCHighByte, DTCMiddleByte, DTCLowByte(FTB), StatusOfDTC]
     */
    fun decodeUdsDtcReport(positivePayload: List<Byte>): List<DiagnosticTroubleCode> {
        if (positivePayload.size < 6) return emptyList()
        if ((positivePayload[0].toInt() and 0xFF) != 0x02) return emptyList()

        val result = mutableListOf<DiagnosticTroubleCode>()
        var idx = 2
        while (idx + 3 < positivePayload.size) {
            val high = positivePayload[idx].toInt() and 0xFF
            val mid = positivePayload[idx + 1].toInt() and 0xFF
            val ftb = positivePayload[idx + 2].toInt() and 0xFF
            val status = positivePayload[idx + 3].toInt() and 0xFF
            idx += 4

            if (high == 0 && mid == 0 && ftb == 0) continue
            val baseCode = decodeTwoByteDtc(high, mid)
            val fullCode = if (ftb != 0) "$baseCode-${byteToHex(ftb.toByte())}" else baseCode
            val type = when {
                (status and 0x08) != 0 -> DtcType.STORED      // confirmedDTC
                (status and 0x04) != 0 -> DtcType.PENDING     // pendingDTC
                else -> DtcType.PERMANENT
            }
            result.add(
                DiagnosticTroubleCode(
                    code = fullCode,
                    description = "UDS Status 0x${byteToHex(status.toByte())}",
                    type = type
                )
            )
        }
        return result
    }

    private fun decodeTwoByteDtc(a: Int, b: Int): String {
        val prefix = when ((a ushr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val d2 = (a ushr 4) and 0x03
        val d3 = (a and 0x0F).toString(16).uppercase()
        val d4 = ((b ushr 4) and 0x0F).toString(16).uppercase()
        val d5 = (b and 0x0F).toString(16).uppercase()
        return "$prefix$d2$d3$d4$d5"
    }

    fun describeNrc(nrc: Int): String = when (nrc and 0xFF) {
        0x10 -> "generalReject"
        0x11 -> "serviceNotSupported"
        0x12 -> "subFunctionNotSupported"
        0x13 -> "incorrectMessageLengthOrInvalidFormat"
        0x14 -> "responseTooLong"
        0x21 -> "busyRepeatRequest"
        0x22 -> "conditionsNotCorrect"
        0x24 -> "requestSequenceError"
        0x25 -> "noResponseFromSubnetComponent"
        0x26 -> "failurePreventsExecutionOfRequestedAction"
        0x31 -> "requestOutOfRange"
        0x33 -> "securityAccessDenied"
        0x35 -> "invalidKey"
        0x36 -> "exceededNumberOfAttempts"
        0x37 -> "requiredTimeDelayNotExpired"
        0x70 -> "uploadDownloadNotAccepted"
        0x71 -> "transferDataSuspended"
        0x72 -> "generalProgrammingFailure"
        0x73 -> "wrongBlockSequenceCounter"
        0x78 -> "requestCorrectlyReceivedResponsePending"
        0x7E -> "subFunctionNotSupportedInActiveSession"
        0x7F -> "serviceNotSupportedInActiveSession"
        else -> "NRC_0x${byteToHex(nrc.toByte())}"
    }

    private fun formatBytes(bytes: List<Int>): String =
        bytes.joinToString("") { (it and 0xFF).toString(16).uppercase().padStart(2, '0') }

    private fun byteToHex(b: Byte): String =
        (b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
}
