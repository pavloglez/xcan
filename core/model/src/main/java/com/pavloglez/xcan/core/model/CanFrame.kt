package com.pavloglez.xcan.core.model

data class CanFrame(
    val timestampUs: Long,
    val id: Int,
    val isExtended: Boolean,
    val data: List<Byte>
) {
    val dlc: Int get() = data.size

    fun idHex(): String = if (isExtended) {
        id.toUInt().toString(16).uppercase().padStart(8, '0')
    } else {
        id.toUInt().toString(16).uppercase().padStart(3, '0')
    }

    fun dataHex(separator: String = " "): String =
        data.joinToString(separator) { byte ->
            (byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
        }
}
