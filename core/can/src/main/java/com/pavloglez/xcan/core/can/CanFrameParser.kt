package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.CanFrame

sealed interface CanLineParseResult {
    data class Frame(val frame: CanFrame) : CanLineParseResult
    data object Overflow : CanLineParseResult
    data class BusError(val token: String) : CanLineParseResult
    data object Ignored : CanLineParseResult
}

/**
 * Parses ELM327 / STN monitor lines (with headers enabled via ATH1) into [CanFrame].
 * Supports both wire-packed (ATS0 ATL0 ATD0) and spaced outputs for 11-bit and 29-bit CAN IDs.
 */
object CanFrameParser {

    private val NON_FRAME_TOKENS = setOf("OK", "NO DATA", "NODATA", "SEARCHING...", "?")
    private val HEX_REGEX = Regex("^[0-9A-F]+$")

    fun parseLine(
        rawLine: String,
        timestampUs: Long,
        expectExtended: Boolean? = null,
        hasExplicitDlcByte: Boolean = false
    ): CanLineParseResult {
        val trimmed = rawLine.trim().uppercase()
        if (trimmed.isEmpty() || trimmed in NON_FRAME_TOKENS) {
            return CanLineParseResult.Ignored
        }
        if (trimmed.contains("BUFFER FULL") || trimmed.contains("STOPPED")) {
            return CanLineParseResult.Overflow
        }
        if (trimmed.contains("CAN ERROR") ||
            trimmed.contains("RX ERROR") ||
            trimmed.contains("DATA ERROR") ||
            trimmed.contains("BUS ERROR") ||
            trimmed.contains("BUS INIT") ||
            trimmed.contains("LV RESET")
        ) {
            return CanLineParseResult.BusError(trimmed)
        }

        val frame = if (trimmed.contains(' ')) {
            parseSpaced(trimmed, timestampUs, expectExtended, hasExplicitDlcByte)
        } else {
            parsePacked(trimmed, timestampUs, expectExtended, hasExplicitDlcByte)
        }
        return if (frame != null) CanLineParseResult.Frame(frame) else CanLineParseResult.Ignored
    }

    private fun parseSpaced(
        line: String,
        timestampUs: Long,
        expectExtended: Boolean?,
        hasExplicitDlcByte: Boolean
    ): CanFrame? {
        val tokens = line.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty() || !tokens.all { HEX_REGEX.matches(it) }) return null

        val first = tokens[0]
        val isExtended: Boolean
        val idHex: String
        var payloadStartIdx: Int

        when {
            first.length == 8 -> {
                isExtended = true
                idHex = first
                payloadStartIdx = 1
            }
            first.length == 3 -> {
                isExtended = false
                idHex = first
                payloadStartIdx = 1
            }
            // ELM327 spaced 29-bit header: 4 x 2-hex bytes (e.g., "18 DA F1 10 03 7F 22 31")
            first.length == 2 && tokens.size >= 4 && tokens.take(4).all { it.length == 2 } &&
                (expectExtended != false) -> {
                isExtended = true
                idHex = tokens.take(4).joinToString("")
                payloadStartIdx = 4
            }
            else -> return null
        }

        if (hasExplicitDlcByte && payloadStartIdx < tokens.size && tokens[payloadStartIdx].length == 1) {
            payloadStartIdx++
        }

        val dataTokens = tokens.drop(payloadStartIdx)
        if (dataTokens.size > 8) return null
        if (!dataTokens.all { it.length == 2 }) return null

        val id = idHex.toLongOrNull(16)?.toInt() ?: return null
        val bytes = dataTokens.map { it.toInt(16).toByte() }
        return CanFrame(
            timestampUs = timestampUs,
            id = id,
            isExtended = isExtended,
            data = bytes
        )
    }

    private fun parsePacked(
        line: String,
        timestampUs: Long,
        expectExtended: Boolean?,
        hasExplicitDlcByte: Boolean
    ): CanFrame? {
        if (!HEX_REGEX.matches(line)) return null

        val isExtended = when (expectExtended) {
            true -> true
            false -> false
            null -> inferExtendedFromPackedLength(line.length, hasExplicitDlcByte)
        }

        val idLen = if (isExtended) 8 else 3
        val dlcLen = if (hasExplicitDlcByte) 1 else 0
        if (line.length < idLen + dlcLen) return null

        val idHex = line.substring(0, idLen)
        val payloadHex = line.substring(idLen + dlcLen)
        if (payloadHex.length % 2 != 0) return null

        val byteCount = payloadHex.length / 2
        if (byteCount > 8) return null

        if (hasExplicitDlcByte) {
            val declaredDlc = line.substring(idLen, idLen + 1).toIntOrNull(16) ?: return null
            if (declaredDlc != byteCount) return null
        }

        val id = idHex.toLongOrNull(16)?.toInt() ?: return null
        val bytes = List(byteCount) { idx ->
            payloadHex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        return CanFrame(
            timestampUs = timestampUs,
            id = id,
            isExtended = isExtended,
            data = bytes
        )
    }

    private fun inferExtendedFromPackedLength(length: Int, hasExplicitDlcByte: Boolean): Boolean {
        val dlcOffset = if (hasExplicitDlcByte) 1 else 0
        val payloadIf11 = length - 3 - dlcOffset
        val payloadIf29 = length - 8 - dlcOffset
        val valid11 = payloadIf11 in 0..16 && payloadIf11 % 2 == 0
        val valid29 = payloadIf29 in 0..16 && payloadIf29 % 2 == 0
        // Packed 11-bit (3 + 2n = odd without DLC) and 29-bit (8 + 2n = even without DLC) have opposite parity!
        return when {
            valid29 && !valid11 -> true
            valid11 && !valid29 -> false
            else -> length >= 8 + dlcOffset
        }
    }
}
