package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.ImReadinessStatus
import com.pavloglez.xcan.core.model.MonitorState
import com.pavloglez.xcan.core.model.ReadinessMonitor

/**
 * Decodes SAE J1979 Mode 01 PID 01 (Monitor status since DTCs cleared: 41 01 AA BB CC DD).
 */
object ReadinessParser {
    private const val RESPONSE_PREFIX = "4101"

    fun parse(rawResponse: String): ImReadinessStatus? {
        val clean = rawResponse
            .lines()
            .joinToString("") { line -> line.replace(Regex("^[0-9A-Fa-f]:"), "") }
            .uppercase()
            .replace(Regex(BluetoothConstants.REGEX_NON_HEX), "")

        val idx = clean.indexOf(RESPONSE_PREFIX)
        if (idx == -1 || clean.length < idx + RESPONSE_PREFIX.length + 8) return null

        val payload = clean.substring(idx + RESPONSE_PREFIX.length, idx + RESPONSE_PREFIX.length + 8)
        val a = payload.substring(0, 2).toIntOrNull(16) ?: return null
        val b = payload.substring(2, 4).toIntOrNull(16) ?: return null
        val c = payload.substring(4, 6).toIntOrNull(16) ?: return null
        val d = payload.substring(6, 8).toIntOrNull(16) ?: return null

        val milOn = (a and 0x80) != 0
        val dtcCount = a and 0x7F
        val isCompression = (b and 0x08) != 0

        val continuous = listOf(
            ReadinessMonitor("MISFIRE", "MISFIRE", bitState(b, availBit = 0, incompleteBit = 4)),
            ReadinessMonitor("FUEL_SYSTEM", "FUEL SYSTEM", bitState(b, availBit = 1, incompleteBit = 5)),
            ReadinessMonitor("COMPONENTS", "COMPONENTS", bitState(b, availBit = 2, incompleteBit = 6))
        )

        val nonContinuous = if (!isCompression) {
            listOf(
                ReadinessMonitor("CATALYST", "CATALYST", byteState(c, d, bit = 0)),
                ReadinessMonitor("EVAP", "EVAP SYSTEM", byteState(c, d, bit = 2)),
                ReadinessMonitor("O2_SENSOR", "O2 SENSOR", byteState(c, d, bit = 5)),
                ReadinessMonitor("EGR", "EGR SYSTEM", byteState(c, d, bit = 7))
            )
        } else {
            listOf(
                ReadinessMonitor("NMHC", "NMHC CATALYST", byteState(c, d, bit = 0)),
                ReadinessMonitor("NOX_SCR", "NOX / SCR", byteState(c, d, bit = 1)),
                ReadinessMonitor("BOOST", "BOOST PRESS", byteState(c, d, bit = 3)),
                ReadinessMonitor("EGS", "EXH GAS SENSOR", byteState(c, d, bit = 5)),
                ReadinessMonitor("PM_FILTER", "PM FILTER", byteState(c, d, bit = 6)),
                ReadinessMonitor("EGR_VVT", "EGR / VVT", byteState(c, d, bit = 7))
            )
        }

        return ImReadinessStatus(
            milOn = milOn,
            ecuDtcCount = dtcCount,
            isCompressionIgnition = isCompression,
            monitors = continuous + nonContinuous
        )
    }

    private fun bitState(byteVal: Int, availBit: Int, incompleteBit: Int): MonitorState {
        val supported = ((byteVal ushr availBit) and 1) == 1
        if (!supported) return MonitorState.NOT_SUPPORTED
        val incomplete = ((byteVal ushr incompleteBit) and 1) == 1
        return if (incomplete) MonitorState.INCOMPLETE else MonitorState.READY
    }

    private fun byteState(availByte: Int, incompleteByte: Int, bit: Int): MonitorState {
        val supported = ((availByte ushr bit) and 1) == 1
        if (!supported) return MonitorState.NOT_SUPPORTED
        val incomplete = ((incompleteByte ushr bit) and 1) == 1
        return if (incomplete) MonitorState.INCOMPLETE else MonitorState.READY
    }
}
