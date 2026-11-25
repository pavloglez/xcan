package com.pavloglez.xcan.core.model

/**
 * Central repository of OBD-II protocol constants defined by SAE J1979.
 * Shared across :core:bluetooth, :core:data, and feature modules.
 */
object ObdConstants {
    // --- Byte math ---
    const val BYTE_MAX_FLOAT = 255f
    const val HIGH_BYTE_MULTIPLIER = 256
    const val PERCENT_SCALE = 100f
    const val NIBBLE_MASK = 0xF
    const val NIBBLE_SHIFT = 4

    // --- SAE J1979 formula constants ---
    const val TEMP_OFFSET_CELSIUS = 40f
    const val RPM_DIVISOR = 4f
    const val TIMING_ADVANCE_DIVISOR = 2f
    const val TIMING_ADVANCE_OFFSET = 64f
    const val MAF_DIVISOR = 100f
    const val FUEL_TRIM_OFFSET = 128f
    const val FUEL_TRIM_DIVISOR = 128f
    const val VOLTAGE_DIVISOR = 1000f
    const val EQUIV_RATIO_SCALE = 2f
    const val EQUIV_RATIO_DIVISOR = 65536f
    const val STOICH_AFR_GASOLINE = 14.7f
    const val ODOMETER_DIVISOR = 10f

    // --- Unit conversion ---
    const val KMH_TO_MPH = 0.621371f
    /** Correct floating-point scale (fixes integer division bug from 9/5 = 1). */
    const val CELSIUS_TO_FAHRENHEIT_SCALE = 1.8f
    const val CELSIUS_TO_FAHRENHEIT_OFFSET = 32f

    // --- Service response prefixes ---
    const val SERVICE_01_RESPONSE_PREFIX = "41"
    const val SERVICE_01_MODE = "01"
    const val SERVICE_02_RESPONSE_PREFIX = "42"
    const val SERVICE_02_MODE = "02"
    const val SERVICE_03_RESPONSE_PREFIX = "43"
    const val SERVICE_07_RESPONSE_PREFIX = "47"
    const val SERVICE_0A_RESPONSE_PREFIX = "4A"
    const val CLEAR_DTC_SUCCESS_PREFIX = "44"
    const val RESPONSE_OK = "OK"

    // --- Formula identifiers (legacy string-based ObdSensor path) ---
    const val FORMULA_RAW = "RAW"
    const val FORMULA_RPM = "(A*256+B)/4"
    const val FORMULA_SINGLE_BYTE = "A"
    const val FORMULA_PERCENT = "(A*100)/255"
    const val FORMULA_TEMP = "A-40"
    const val FORMULA_MAF = "(A*256+B)/100"
    const val FORMULA_TWO_BYTE = "A*256+B"
    const val FORMULA_FUEL_TRIM = "(A-128)*100/128"
    const val FORMULA_VOLTAGE = "(A*256+B)/1000"
    const val FORMULA_EQUIV_RATIO = "(A*256+B)*2/65536"
    const val FORMULA_ODOMETER = "(A*16777216+B*65536+C*256+D)/10"

    // --- Unknown sensor sentinel ---
    const val UNKNOWN_EXPECTED_BYTES = -1

    // --- Gauge defaults ---
    const val DEFAULT_MAX_RPM = 8000f
    const val DEFAULT_REDLINE_RPM = 6500f
    const val DEFAULT_MAX_SPEED_KMH = 220f
    const val DEFAULT_MAX_SPEED_MPH = 140f
    const val DEFAULT_MAX_GAUGE_VALUE = 100f

    // --- Default PID sets ---
    val DEFAULT_FAST_PIDS = setOf("010C", "010D", "0104", "0111", "0110", "010B", "01A4")
    val DEFAULT_SLOW_PIDS = setOf("0105", "010F", "0146", "015C", "0142", "0144", "0106", "0107")
    val DEFAULT_SELECTED_SENSORS = setOf("010C", "010D", "0104", "0105")
    val BENTO_DASHBOARD_PIDS = setOf("010C", "010D", "0104", "0105", "010F", "0110", "010B", "0146", "0144", "0142", "01A4")
    val TRACK_MODE_PIDS = setOf("010C", "010D", "0105", "015C", "010F", "0111", "0142", "01A4")

    // --- PID hex references ---
    const val PID_MONITOR_STATUS = "0101"
    const val PID_ENGINE_LOAD = "0104"
    const val PID_COOLANT_TEMP = "0105"
    const val PID_SHORT_FUEL_TRIM_B1 = "0106"
    const val PID_LONG_FUEL_TRIM_B1 = "0107"
    const val PID_INTAKE_MAP = "010B"
    const val PID_ENGINE_RPM = "010C"
    const val PID_VEHICLE_SPEED = "010D"
    const val PID_INTAKE_TEMP = "010F"
    const val PID_MAF_FLOW = "0110"
    const val PID_THROTTLE_POS = "0111"
    const val PID_CONTROL_VOLTAGE = "0142"
    const val PID_EQUIV_RATIO = "0144"
    const val PID_AMBIENT_TEMP = "0146"
    const val PID_OIL_TEMP = "015C"
    const val PID_ACTUAL_GEAR = "01A4"
    const val PID_ODOMETER = "01A6"

    // --- Raw byte packing ---
    const val RAW_BYTE2_DIVISOR = 1000f

    // --- Minimum response length ---
    const val MIN_OBD_RESPONSE_LENGTH = 4
    const val HEADER_HEX_LENGTH = 4

    // --- Validation ---
    const val MIN_CAR_YEAR = 1886
    const val MAX_FUTURE_MODEL_YEAR_OFFSET = 1
    const val DEFAULT_FALLBACK_CAR_YEAR = 2000

    // --- ViewModel shared ---
    const val STOP_TIMEOUT_MS = 5000L
}
