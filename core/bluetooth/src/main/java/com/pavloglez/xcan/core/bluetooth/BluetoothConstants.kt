package com.pavloglez.xcan.core.bluetooth

/**
 * Constants for BLE/ELM327/STN hardware communication.
 */
object BluetoothConstants {
    // --- ELM327 AT commands ---
    const val CMD_RESET = "ATZ"
    const val CMD_DEFAULTS = "ATD"
    const val CMD_ECHO_OFF = "ATE0"
    const val CMD_LINEFEEDS_OFF = "ATL0"
    const val CMD_SPACES_OFF = "ATS0"
    const val CMD_HEADERS_OFF = "ATH0"
    const val CMD_HEADERS_ON = "ATH1"
    const val CMD_DLC_OFF = "ATD0"
    const val CMD_DLC_ON = "ATD1"
    const val CMD_AUTO_FORMAT_OFF = "ATCAF0"
    const val CMD_AUTO_FORMAT_ON = "ATCAF1"
    const val CMD_ALLOW_LONG = "ATAL"
    const val CMD_AUTO_PROTOCOL = "ATSP0"
    const val CMD_DESCRIBE_PROTOCOL = "ATDP"
    const val CMD_DESCRIBE_PROTOCOL_NUM = "ATDPN"
    const val CMD_READ_VOLTAGE = "ATRV"
    const val CMD_VERSION_ELM = "ATI"
    const val CMD_VERSION_STN = "STI"
    const val CMD_DEVICE_ID_STN = "STDI"
    const val CMD_MONITOR_ALL_ELM = "ATMA"
    const val CMD_MONITOR_ALL_STN = "STMA"
    const val CMD_CLEAR_CAN_FILTER = "ATCRA"
    const val CMD_STN_CLEAR_FILTERS = "STFAC"
    const val CMD_DEFAULT_HEADER_OBD = "ATSH7DF"
    const val CMD_DEFAULT_TIMEOUT = "ATST32"
    const val CMD_FAST_SWEEP_TIMEOUT = "ATST0F" // ~60ms (15 * 4ms)
    const val CMD_READINESS_STATUS = "0101"
    const val CMD_REQUEST_STORED_DTCS = "03"
    const val CMD_REQUEST_PENDING_DTCS = "07"
    const val CMD_REQUEST_PERMANENT_DTCS = "0A"
    const val CMD_CLEAR_DTCS = "04"
    const val CMD_PID_DISCOVERY_01_20 = "0100"
    const val CMD_PID_DISCOVERY_21_40 = "0120"
    const val CMD_PID_DISCOVERY_41_60 = "0140"
    const val CMD_PID_DISCOVERY_61_80 = "0160"
    const val CMD_PID_DISCOVERY_81_A0 = "0180"
    const val CMD_PID_DISCOVERY_A1_C0 = "01A0"
    const val CMD_VEHICLE_SPEED = "010D"

    // Response prefixes for PID discovery
    const val RESP_PID_DISCOVERY_01_20 = "4100"
    const val RESP_PID_DISCOVERY_21_40 = "4120"
    const val RESP_PID_DISCOVERY_41_60 = "4140"
    const val RESP_PID_DISCOVERY_61_80 = "4160"
    const val RESP_PID_DISCOVERY_81_A0 = "4180"
    const val RESP_PID_DISCOVERY_A1_C0 = "41A0"

    // --- Timing (ms) ---
    const val ELM_RESET_DELAY_MS = 600L
    const val ELM_INIT_DELAY_MS = 500L
    const val DEFAULT_COMMAND_TIMEOUT_MS = 2_000L
    const val MONITOR_STOP_TIMEOUT_MS = 1_500L
    const val TELEMETRY_POLL_INTERVAL_MS = 150L
    const val IDLE_POLL_DELAY_MS = 1000L
    const val DTC_REQUEST_TIMEOUT_MS = 3000L
    const val PID_DISCOVERY_TIMEOUT_MS = 3000L
    const val UDS_PENDING_TIMEOUT_MS = 5_000L
    const val GATEWAY_PROBE_WINDOW_MS = 1_500L

    // --- Connection backoff ---
    const val BACKOFF_STEP_MS = 1000L
    const val MAX_BACKOFF_DELAY_MS = 5000L
    const val MAX_CONNECT_RETRIES = 3

    // --- Buffer/flow ---
    const val LOG_BUFFER_CAPACITY = 100
    const val MAX_CONNECTION_LOGS = 100
    const val CAN_FRAME_BUFFER_CAPACITY = 4_096

    // --- Scheduler ---
    const val SLOW_PID_POLL_INTERVAL = 10L
    const val VOLTAGE_POLL_INTERVAL = 25L
    const val PIDS_PER_DISCOVERY_BLOCK = 32

    // --- BLE scan name filters ---
    val BLE_NAME_FILTERS = listOf("OBD", "ELM", "LINK", "V-LINK", "VLINKER", "STN", "CARISTA", "IOS-VLINK")

    // --- DTC parsing ---
    const val EMPTY_DTC_HEX = "0000"
    const val DTC_CATEGORY_BIT_SHIFT = 6
    const val DTC_CHAR2_SHIFT = 4
    const val DTC_CHAR2_MASK = 0x3
    const val HEX_CHARS_PER_DTC = 4
    const val DTC_COUNT_HEX_LEN = 2
    const val MIN_PID_BITMAP_LENGTH = 12

    // --- ELM327 response tokens ---
    const val ELM_PROMPT = ">"
    const val ELM_NO_DATA = "NODATA"
    const val ELM_NO_DATA_SPACED = "NO DATA"
    const val ELM_ERROR = "ERROR"
    const val ELM_UNKNOWN_CMD = "?"
    const val ELM_BUFFER_FULL = "BUFFER FULL"
    const val ELM_STOPPED = "STOPPED"
    const val ELM_CAN_ERROR = "CAN ERROR"
    const val ELM_BUS_INIT_ERROR = "BUS INIT"
    const val ELM_UNABLE_TO_CONNECT = "UNABLE TO CONNECT"
    const val ELM_SEARCHING = "SEARCHING..."

    // --- Validation regex ---
    const val REGEX_NON_HEX = "[^0-9A-F]"
    const val PID_VALIDATION_REGEX = "^[0-9A-Fa-f]{2,6}$"
    const val MAC_REGEX_PATTERN = "([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})"
    const val MAC_MASK_PREFIX = "XX:XX:XX:XX:"
    const val MAC_UNMASKED_CHARS = 5

    // --- Virtual Demo Adapter ---
    const val VIRTUAL_ADAPTER_ADDRESS = "DEMO:ELM327:VIRTUAL"
    const val VIRTUAL_ADAPTER_NAME = "XCan Virtual STN2255"
    const val VIRTUAL_TELEMETRY_POLL_INTERVAL_MS = 35L
    const val VIRTUAL_COMMAND_LATENCY_MS = 10L
    const val VIRTUAL_CAN_FRAME_INTERVAL_MS = 20L
}
