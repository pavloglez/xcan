package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.StandardPid

/**
 * Decodes SAE J1979 Mode 02 (Freeze Frame) responses formatted as `42 <PID> <FRAME_NO> <DATA...>`.
 */
object FreezeFrameParser {

    fun parseTriggerDtc(rawResponse: String): String? {
        val clean = sanitizeHex(rawResponse)
        val prefix = "4202"
        val idx = clean.indexOf(prefix)
        // 42 02 <frame:2> <dtc:4> = 4 + 2 + 4 = 10 hex chars
        if (idx == -1 || clean.length < idx + 10) return null
        val dtcHex = clean.substring(idx + 6, idx + 10)
        if (dtcHex == BluetoothConstants.EMPTY_DTC_HEX) return null
        return DtcParser.decodeDtcHex(dtcHex)
    }

    fun parsePidValue(rawResponse: String, pidHex: String): Float? {
        val pid = StandardPid.fromHex(pidHex) ?: return null
        val clean = sanitizeHex(rawResponse)
        val prefix = "42${pid.pidHex.uppercase()}"
        val idx = clean.indexOf(prefix)
        // 42 <pid:2> <frame:2> <bytes: expected*2>
        val headerAndFrameChars = 6
        val requiredChars = headerAndFrameChars + (pid.bytesReturned * 2)
        if (idx == -1 || clean.length < idx + requiredChars) return null

        val bytes = ByteArray(pid.bytesReturned)
        for (i in 0 until pid.bytesReturned) {
            val start = idx + headerAndFrameChars + (i * 2)
            val parsed = clean.substring(start, start + 2).toIntOrNull(16) ?: return null
            bytes[i] = parsed.toByte()
        }
        return runCatching { pid.decode(bytes) }.getOrNull()
    }

    private fun sanitizeHex(raw: String): String =
        raw.lines()
            .joinToString("") { line -> line.replace(Regex("^[0-9A-Fa-f]:"), "") }
            .uppercase()
            .replace(Regex(BluetoothConstants.REGEX_NON_HEX), "")
}
