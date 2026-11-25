package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.CanFrame

/**
 * Formats [CanFrame] records into Linux SocketCAN `candump -L` format,
 * directly importable into SavvyCAN, `canplayer`, and Python `cantools`.
 *
 * Example: `(1732560000.123456) can0 7E8#064100BE3EB813`
 */
object CandumpFormatter {

    fun formatLine(frame: CanFrame, interfaceName: String = "can0"): String {
        val seconds = frame.timestampUs / 1_000_000L
        val micros = (frame.timestampUs % 1_000_000L).coerceAtLeast(0L)
        val microsPadded = micros.toString().padStart(6, '0')
        val idHex = frame.idHex()
        val dataHex = frame.dataHex(separator = "")
        return "($seconds.$microsPadded) $interfaceName $idHex#$dataHex"
    }
}

/**
 * Formats [CanFrame] records into standard CSV for spreadsheet or Python analysis.
 */
object CsvFormatter {

    const val HEADER = "timestamp_us,can_id,extended,dlc,data_hex"

    fun formatLine(frame: CanFrame): String {
        val idHex = frame.idHex()
        val dataHex = frame.dataHex(separator = " ")
        return "${frame.timestampUs},$idHex,${frame.isExtended},${frame.dlc},$dataHex"
    }
}
