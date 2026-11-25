package com.pavloglez.xcan.core.model

enum class CanBusProfile(
    val displayName: String,
    val shortName: String,
    val elmProtocolCmd: String,
    val stnProtocolCmd: String?,
    val baudRateKbps: Int,
    val isExtended: Boolean,
    val requiresStn: Boolean
) {
    AUTO(
        displayName = "Auto (OBD-II)",
        shortName = "AUTO",
        elmProtocolCmd = "ATSP0",
        stnProtocolCmd = null,
        baudRateKbps = 500,
        isExtended = false,
        requiresStn = false
    ),
    HS_CAN_11_500(
        displayName = "HS-CAN 11-bit 500k",
        shortName = "HS-11/500",
        elmProtocolCmd = "ATSP6",
        stnProtocolCmd = "STP33",
        baudRateKbps = 500,
        isExtended = false,
        requiresStn = false
    ),
    HS_CAN_29_500(
        displayName = "HS-CAN 29-bit 500k",
        shortName = "HS-29/500",
        elmProtocolCmd = "ATSP7",
        stnProtocolCmd = "STP34",
        baudRateKbps = 500,
        isExtended = true,
        requiresStn = false
    ),
    HS_CAN_11_250(
        displayName = "HS-CAN 11-bit 250k",
        shortName = "HS-11/250",
        elmProtocolCmd = "ATSP8",
        stnProtocolCmd = "STP35",
        baudRateKbps = 250,
        isExtended = false,
        requiresStn = false
    ),
    HS_CAN_29_250(
        displayName = "HS-CAN 29-bit 250k",
        shortName = "HS-29/250",
        elmProtocolCmd = "ATSP9",
        stnProtocolCmd = "STP36",
        baudRateKbps = 250,
        isExtended = true,
        requiresStn = false
    ),
    MS_CAN_125(
        displayName = "MS-CAN 125k (Pins 3/11)",
        shortName = "MS-125",
        elmProtocolCmd = "ATSP6",
        stnProtocolCmd = "STP51",
        baudRateKbps = 125,
        isExtended = false,
        requiresStn = true
    ),
    SW_CAN_33(
        displayName = "SW-CAN 33.3k (Pin 1)",
        shortName = "SW-33",
        elmProtocolCmd = "ATSP6",
        stnProtocolCmd = "STP61",
        baudRateKbps = 33,
        isExtended = false,
        requiresStn = true
    )
}
