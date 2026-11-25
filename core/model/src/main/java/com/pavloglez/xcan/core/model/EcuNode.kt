package com.pavloglez.xcan.core.model

data class EcuNode(
    val requestId: Int,
    val responseId: Int,
    val isExtended: Boolean,
    val busProfile: CanBusProfile = CanBusProfile.HS_CAN_11_500,
    val name: String? = null,
    val vin: String? = null,
    val partNumber: String? = null,
    val softwareVersion: String? = null,
    val dtcCount: Int = 0,
    val dtcs: List<DiagnosticTroubleCode> = emptyList(),
    val supportedDids: List<Int> = emptyList()
) {
    fun requestIdHex(): String = formatCanId(requestId, isExtended)
    fun responseIdHex(): String = formatCanId(responseId, isExtended)

    companion object {
        fun formatCanId(id: Int, isExtended: Boolean): String = if (isExtended) {
            id.toUInt().toString(16).uppercase().padStart(8, '0')
        } else {
            id.toUInt().toString(16).uppercase().padStart(3, '0')
        }
    }
}
