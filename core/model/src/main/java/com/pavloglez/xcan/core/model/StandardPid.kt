package com.pavloglez.xcan.core.model

/**
 * Standard SAE J1979 OBD-II PIDs for Service 01 (Current Data).
 *
 * Each PID defines its expected response size and a lambda to decode the
 * raw bytes into a physical floating-point value.
 */
enum class StandardPid(
    val mode: String,
    val pidHex: String,
    val bytesReturned: Int,
    val description: String,
    val unit: String,
    val decode: (ByteArray) -> Float
) {
    // 01 04 - Calculated Engine Load
    ENGINE_LOAD("01", "04", 1, "Calculated engine load", "%", {
        (it[0].toUByte().toFloat() * ObdConstants.PERCENT_SCALE) / ObdConstants.BYTE_MAX_FLOAT
    }),

    // 01 05 - Engine Coolant Temperature
    COOLANT_TEMP("01", "05", 1, "Engine coolant temperature", "°C", {
        it[0].toUByte().toFloat() - ObdConstants.TEMP_OFFSET_CELSIUS
    }),

    // 01 06 - Short Term Fuel Trim Bank 1
    SHORT_TERM_FUEL_TRIM_B1("01", "06", 1, "Short term fuel trim (Bank 1)", "%", {
        ((it[0].toUByte().toFloat() - ObdConstants.FUEL_TRIM_OFFSET) * ObdConstants.PERCENT_SCALE) / ObdConstants.FUEL_TRIM_DIVISOR
    }),

    // 01 07 - Long Term Fuel Trim Bank 1
    LONG_TERM_FUEL_TRIM_B1("01", "07", 1, "Long term fuel trim (Bank 1)", "%", {
        ((it[0].toUByte().toFloat() - ObdConstants.FUEL_TRIM_OFFSET) * ObdConstants.PERCENT_SCALE) / ObdConstants.FUEL_TRIM_DIVISOR
    }),

    // 01 0B - Intake Manifold Absolute Pressure
    INTAKE_PRESSURE("01", "0B", 1, "Intake manifold absolute pressure", "kPa", {
        it[0].toUByte().toFloat()
    }),

    // 01 0C - Engine RPM
    ENGINE_RPM("01", "0C", 2, "Engine RPM", "rpm", {
        ((it[0].toUByte().toInt() * ObdConstants.HIGH_BYTE_MULTIPLIER) + it[1].toUByte().toInt()) / ObdConstants.RPM_DIVISOR
    }),

    // 01 0D - Vehicle Speed
    VEHICLE_SPEED("01", "0D", 1, "Vehicle speed", "km/h", {
        it[0].toUByte().toFloat()
    }),

    // 01 0E - Timing Advance
    TIMING_ADVANCE("01", "0E", 1, "Timing advance", "°", {
        (it[0].toUByte().toFloat() / ObdConstants.TIMING_ADVANCE_DIVISOR) - ObdConstants.TIMING_ADVANCE_OFFSET
    }),

    // 01 0F - Intake Air Temperature
    INTAKE_TEMP("01", "0F", 1, "Intake air temperature", "°C", {
        it[0].toUByte().toFloat() - ObdConstants.TEMP_OFFSET_CELSIUS
    }),

    // 01 10 - MAF Air Flow Rate
    MAF_AIR_FLOW("01", "10", 2, "MAF air flow rate", "grams/sec", {
        ((it[0].toUByte().toInt() * ObdConstants.HIGH_BYTE_MULTIPLIER) + it[1].toUByte().toInt()) / ObdConstants.MAF_DIVISOR
    }),

    // 01 11 - Throttle Position
    THROTTLE_POSITION("01", "11", 1, "Throttle position", "%", {
        (it[0].toUByte().toFloat() * ObdConstants.PERCENT_SCALE) / ObdConstants.BYTE_MAX_FLOAT
    }),

    // 01 1F - Run Time Since Engine Start
    RUN_TIME("01", "1F", 2, "Run time since engine start", "sec", {
        ((it[0].toUByte().toInt() * ObdConstants.HIGH_BYTE_MULTIPLIER) + it[1].toUByte().toInt()).toFloat()
    }),

    // 01 2F - Fuel Tank Level Input
    FUEL_LEVEL("01", "2F", 1, "Fuel tank level", "%", {
        (it[0].toUByte().toFloat() * ObdConstants.PERCENT_SCALE) / ObdConstants.BYTE_MAX_FLOAT
    }),

    // 01 33 - Barometric Pressure
    BAROMETRIC_PRESSURE("01", "33", 1, "Barometric pressure", "kPa", {
        it[0].toUByte().toFloat()
    }),

    // 01 42 - Control Module Voltage
    CONTROL_MODULE_VOLTAGE("01", "42", 2, "Control module voltage", "V", {
        ((it[0].toUByte().toInt() * ObdConstants.HIGH_BYTE_MULTIPLIER) + it[1].toUByte().toInt()) / ObdConstants.VOLTAGE_DIVISOR
    }),

    // 01 44 - Commanded Equivalence Ratio (Lambda)
    COMMANDED_EQUIV_RATIO("01", "44", 2, "Commanded equivalence ratio", "λ", {
        val raw = (it[0].toUByte().toInt() * ObdConstants.HIGH_BYTE_MULTIPLIER) + it[1].toUByte().toInt()
        (raw * ObdConstants.EQUIV_RATIO_SCALE) / ObdConstants.EQUIV_RATIO_DIVISOR
    }),

    // 01 46 - Ambient Air Temperature
    AMBIENT_AIR_TEMP("01", "46", 1, "Ambient air temperature", "°C", {
        it[0].toUByte().toFloat() - ObdConstants.TEMP_OFFSET_CELSIUS
    }),

    // 01 5C - Engine Oil Temperature
    ENGINE_OIL_TEMP("01", "5C", 1, "Engine oil temperature", "°C", {
        it[0].toUByte().toFloat() - ObdConstants.TEMP_OFFSET_CELSIUS
    }),

    // 01 A4 - Transmission Actual Gear (SAE J1979-DA: upper nibble of byte B when bit A0=1)
    ACTUAL_GEAR("01", "A4", 4, "Transmission actual gear", "gear", {
        val b = it[1].toUByte().toInt()
        ((b ushr ObdConstants.NIBBLE_SHIFT) and ObdConstants.NIBBLE_MASK).toFloat()
    }),

    // 01 A6 - Odometer (0.1 km/bit unsigned 32-bit)
    ODOMETER("01", "A6", 4, "Odometer", "km", {
        val raw = (it[0].toUByte().toLong() shl 24) or
            (it[1].toUByte().toLong() shl 16) or
            (it[2].toUByte().toLong() shl 8) or
            it[3].toUByte().toLong()
        raw.toFloat() / ObdConstants.ODOMETER_DIVISOR
    });

    companion object {
        private val map = entries.associateBy { it.pidHex.uppercase() }

        /**
         * Finds a StandardPid by its hexadecimal string (e.g. "0C" or "A6").
         */
        fun fromHex(pidHex: String): StandardPid? = map[pidHex.uppercase()]
    }
}
