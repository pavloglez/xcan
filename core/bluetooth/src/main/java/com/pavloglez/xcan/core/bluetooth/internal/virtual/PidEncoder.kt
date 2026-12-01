package com.pavloglez.xcan.core.bluetooth.internal.virtual

import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.StandardPid
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Stateless wire encoder for SAE J1979 OBD-II (Modes 01, 02, 03, 07, 0A),
 * PID discovery bitmaps, and ISO 15765-2 (ISO-TP) single/multi-frame CAN lines.
 */
internal object PidEncoder {

    data class DiscoveryBlock(
        val command: String,
        val responsePrefix: String,
        val bitmapHex: String
    ) {
        val unframedResponse: String get() = "$responsePrefix$bitmapHex"
    }

    private val discoveryBlockRanges = listOf(
        Triple("0100", "4100", 0x01),
        Triple("0120", "4120", 0x21),
        Triple("0140", "4140", 0x41),
        Triple("0160", "4160", 0x61),
        Triple("0180", "4180", 0x81),
        Triple("01A0", "41A0", 0xA1)
    )

    val allDiscoveryBlocks: Map<String, DiscoveryBlock> by lazy {
        val supportedPidNums = StandardPid.entries
            .map { it.pidHex.toInt(16) }
            .toSet() + 0x01 // Mode 01 PID 01 (Monitor status / I/M readiness)

        val maxSupportedPid = supportedPidNums.maxOrNull() ?: 0x01
        discoveryBlockRanges.associate { (cmd, respPrefix, rangeStart) ->
            val rangeEnd = rangeStart + 31
            val hasNext = maxSupportedPid > rangeEnd && cmd != "01A0"
            val bitmapHex = encodePidDiscoveryBitmap(
                supportedPidNumbers = supportedPidNums,
                rangeStartPid = rangeStart,
                hasNextRange = hasNext
            )
            cmd to DiscoveryBlock(cmd, respPrefix, bitmapHex)
        }
    }

    fun encodePidDiscoveryBitmap(
        supportedPidNumbers: Set<Int>,
        rangeStartPid: Int,
        hasNextRange: Boolean
    ): String {
        var bitmap = 0L
        for (i in 0 until 31) {
            val pidNum = rangeStartPid + i
            if (pidNum in supportedPidNumbers) {
                bitmap = bitmap or (1L shl (31 - i))
            }
        }
        if (hasNextRange) {
            bitmap = bitmap or 1L
        }
        return String.format(Locale.US, "%08X", bitmap and 0xFFFFFFFFL)
    }

    fun encodePidBytes(pid: StandardPid, physicalValue: Float): ByteArray {
        return when (pid) {
            StandardPid.ENGINE_LOAD,
            StandardPid.THROTTLE_POSITION,
            StandardPid.FUEL_LEVEL -> {
                val raw = ((physicalValue.coerceIn(0f, 100f) * ObdConstants.BYTE_MAX_FLOAT) / ObdConstants.PERCENT_SCALE)
                    .roundToInt()
                    .coerceIn(0, 255)
                byteArrayOf(raw.toByte())
            }

            StandardPid.COOLANT_TEMP,
            StandardPid.INTAKE_TEMP,
            StandardPid.AMBIENT_AIR_TEMP,
            StandardPid.ENGINE_OIL_TEMP -> {
                val raw = (physicalValue + ObdConstants.TEMP_OFFSET_CELSIUS)
                    .roundToInt()
                    .coerceIn(0, 255)
                byteArrayOf(raw.toByte())
            }

            StandardPid.SHORT_TERM_FUEL_TRIM_B1,
            StandardPid.LONG_TERM_FUEL_TRIM_B1 -> {
                val raw = (((physicalValue * ObdConstants.FUEL_TRIM_DIVISOR) / ObdConstants.PERCENT_SCALE) + ObdConstants.FUEL_TRIM_OFFSET)
                    .roundToInt()
                    .coerceIn(0, 255)
                byteArrayOf(raw.toByte())
            }

            StandardPid.INTAKE_PRESSURE,
            StandardPid.VEHICLE_SPEED,
            StandardPid.BAROMETRIC_PRESSURE -> {
                val raw = physicalValue.roundToInt().coerceIn(0, 255)
                byteArrayOf(raw.toByte())
            }

            StandardPid.ENGINE_RPM -> {
                val raw = (physicalValue.coerceAtLeast(0f) * ObdConstants.RPM_DIVISOR)
                    .roundToInt()
                    .coerceIn(0, 0xFFFF)
                byteArrayOf(((raw ushr 8) and 0xFF).toByte(), (raw and 0xFF).toByte())
            }

            StandardPid.TIMING_ADVANCE -> {
                val raw = ((physicalValue + ObdConstants.TIMING_ADVANCE_OFFSET) * ObdConstants.TIMING_ADVANCE_DIVISOR)
                    .roundToInt()
                    .coerceIn(0, 255)
                byteArrayOf(raw.toByte())
            }

            StandardPid.MAF_AIR_FLOW -> {
                val raw = (physicalValue.coerceAtLeast(0f) * ObdConstants.MAF_DIVISOR)
                    .roundToInt()
                    .coerceIn(0, 0xFFFF)
                byteArrayOf(((raw ushr 8) and 0xFF).toByte(), (raw and 0xFF).toByte())
            }

            StandardPid.RUN_TIME -> {
                val raw = physicalValue.coerceAtLeast(0f)
                    .roundToInt()
                    .coerceIn(0, 0xFFFF)
                byteArrayOf(((raw ushr 8) and 0xFF).toByte(), (raw and 0xFF).toByte())
            }

            StandardPid.CONTROL_MODULE_VOLTAGE -> {
                val raw = (physicalValue.coerceAtLeast(0f) * ObdConstants.VOLTAGE_DIVISOR)
                    .roundToInt()
                    .coerceIn(0, 0xFFFF)
                byteArrayOf(((raw ushr 8) and 0xFF).toByte(), (raw and 0xFF).toByte())
            }

            StandardPid.COMMANDED_EQUIV_RATIO -> {
                val raw = ((physicalValue.coerceIn(0f, 1.999f) * ObdConstants.EQUIV_RATIO_DIVISOR) / ObdConstants.EQUIV_RATIO_SCALE)
                    .roundToInt()
                    .coerceIn(0, 0xFFFF)
                byteArrayOf(((raw ushr 8) and 0xFF).toByte(), (raw and 0xFF).toByte())
            }

            StandardPid.ACTUAL_GEAR -> {
                val gearNibble = physicalValue.roundToInt().coerceIn(0, 15)
                byteArrayOf(
                    0x01,
                    ((gearNibble shl ObdConstants.NIBBLE_SHIFT) and 0xF0).toByte(),
                    0x00,
                    0x00
                )
            }

            StandardPid.ODOMETER -> {
                val raw = (physicalValue.coerceAtLeast(0f) * ObdConstants.ODOMETER_DIVISOR)
                    .toLong()
                    .coerceIn(0L, 0xFFFFFFFFL)
                byteArrayOf(
                    ((raw ushr 24) and 0xFFL).toByte(),
                    ((raw ushr 16) and 0xFFL).toByte(),
                    ((raw ushr 8) and 0xFFL).toByte(),
                    (raw and 0xFFL).toByte()
                )
            }
        }
    }

    fun encodeMode01(pid: StandardPid, physicalValue: Float): String {
        val dataHex = bytesToHex(encodePidBytes(pid, physicalValue))
        return "41${pid.pidHex.uppercase()}$dataHex"
    }

    fun encodeMode02(pid: StandardPid, physicalValue: Float, frame: Int = 0): String {
        val dataHex = bytesToHex(encodePidBytes(pid, physicalValue))
        return "42${pid.pidHex.uppercase()}${byteToHex(frame)}$dataHex"
    }

    fun encodeMode02TriggerDtc(dtcCode: String, frame: Int = 0): String {
        return "4202${byteToHex(frame)}${encodeDtcHex(dtcCode)}"
    }

    fun encodeDtcHex(dtcCode: String): String {
        val clean = dtcCode.trim().uppercase()
        require(clean.length == 5) { "Invalid SAE J2012 DTC code: $dtcCode" }
        val categoryBits = when (clean[0]) {
            'P' -> 0
            'C' -> 1
            'B' -> 2
            'U' -> 3
            else -> 0
        }
        val d2 = clean[1].digitToInt(16) and 0x3
        val d3 = clean[2].digitToInt(16) and 0xF
        val d4 = clean[3].digitToInt(16) and 0xF
        val d5 = clean[4].digitToInt(16) and 0xF

        val a = (categoryBits shl 6) or (d2 shl 4) or d3
        val b = (d4 shl 4) or d5
        return "${byteToHex(a)}${byteToHex(b)}"
    }

    fun encodeDtcMode(modeResponsePrefix: String, codes: List<String>): String {
        if (codes.isEmpty()) return "NO DATA"
        val encoded = codes.joinToString("") { encodeDtcHex(it) }
        return "${modeResponsePrefix.uppercase()}${byteToHex(codes.size)}$encoded"
    }

    fun encodeReadiness(
        milOn: Boolean,
        dtcCount: Int,
        clearedRecently: Boolean
    ): String {
        val a = (if (milOn) 0x80 else 0x00) or (dtcCount.coerceIn(0, 0x7F))
        // Spark ignition (bit 3 = 0), continuous Misfire/Fuel/Components supported (bits 0..2 = 1) & complete (bits 4..6 = 0)
        val b = 0x07
        // Non-continuous supported: Catalyst (0), EVAP (2), O2 (5), EGR (7) -> 0xA5
        val c = 0xA5
        // Incomplete flags: EVAP only (0x04) normally, or all 4 incomplete (0xA5) right after Mode 04 clear
        val d = if (clearedRecently) 0xA5 else 0x04
        return "4101${byteToHex(a)}${byteToHex(b)}${byteToHex(c)}${byteToHex(d)}"
    }

    fun encodePackedCanFrame(canId: Int, isExtended: Boolean, data: ByteArray): String {
        val idHex = if (isExtended) {
            String.format(Locale.US, "%08X", canId)
        } else {
            String.format(Locale.US, "%03X", canId and 0x7FF)
        }
        return "$idHex${bytesToHex(data)}"
    }

    fun encodeIsoTpFrames(canId: Int, isExtended: Boolean, payload: ByteArray): List<String> {
        if (payload.isEmpty()) return emptyList()
        if (payload.size <= 7) {
            val frame = ByteArray(8)
            frame[0] = (payload.size and 0x0F).toByte()
            payload.copyInto(frame, destinationOffset = 1)
            return listOf(encodePackedCanFrame(canId, isExtended, frame))
        }

        val frames = mutableListOf<String>()
        val totalLen = payload.size.coerceAtMost(4095)
        val firstFrame = ByteArray(8)
        firstFrame[0] = (0x10 or ((totalLen ushr 8) and 0x0F)).toByte()
        firstFrame[1] = (totalLen and 0xFF).toByte()
        payload.copyInto(firstFrame, destinationOffset = 2, startIndex = 0, endIndex = 6)
        frames.add(encodePackedCanFrame(canId, isExtended, firstFrame))

        var offset = 6
        var seq = 1
        while (offset < totalLen) {
            val cf = ByteArray(8)
            cf[0] = (0x20 or (seq and 0x0F)).toByte()
            val chunkLen = minOf(7, totalLen - offset)
            payload.copyInto(cf, destinationOffset = 1, startIndex = offset, endIndex = offset + chunkLen)
            frames.add(encodePackedCanFrame(canId, isExtended, cf))
            offset += chunkLen
            seq++
        }
        return frames
    }

    fun byteToHex(value: Int): String =
        String.format(Locale.US, "%02X", value and 0xFF)

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { byteToHex(it.toInt()) }
}
