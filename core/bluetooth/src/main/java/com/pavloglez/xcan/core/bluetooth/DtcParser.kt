package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.DtcType

object DtcParser {

    fun parse(hexResponse: String, type: DtcType): List<DiagnosticTroubleCode> {
        return try {
            val uppercaseResp = hexResponse.uppercase()
            if (uppercaseResp.isEmpty() ||
                uppercaseResp.contains(BluetoothConstants.ELM_NO_DATA) ||
                uppercaseResp.contains(BluetoothConstants.ELM_NO_DATA_SPACED) ||
                uppercaseResp.contains(BluetoothConstants.ELM_ERROR)
            ) {
                return emptyList()
            }

            // Strip ISO-TP frame sequence labels ("0:", "1:") before filtering non-hex chars
            val cleanHex = uppercaseResp
                .lines()
                .joinToString("") { line -> line.replace(Regex("^[0-9A-F]:"), "") }
                .replace(Regex(BluetoothConstants.REGEX_NON_HEX), "")

            val prefix = when (type) {
                DtcType.STORED -> "43"
                DtcType.PENDING -> "47"
                DtcType.PERMANENT -> "4A"
            }

            val startIndex = cleanHex.indexOf(prefix)
            if (startIndex == -1) return emptyList()

            if (startIndex + prefix.length + BluetoothConstants.DTC_COUNT_HEX_LEN > cleanHex.length) {
                return emptyList()
            }
            val dataStr = cleanHex.substring(startIndex + prefix.length + BluetoothConstants.DTC_COUNT_HEX_LEN)
            val codes = mutableListOf<DiagnosticTroubleCode>()

            for (i in 0 until dataStr.length step BluetoothConstants.HEX_CHARS_PER_DTC) {
                if (i + BluetoothConstants.HEX_CHARS_PER_DTC <= dataStr.length) {
                    val dtcHex = dataStr.substring(i, i + BluetoothConstants.HEX_CHARS_PER_DTC)
                    if (dtcHex != BluetoothConstants.EMPTY_DTC_HEX) {
                        val parsedCode = decodeDtcHex(dtcHex)
                        val (description, subsystem) = lookupDtcInfo(parsedCode)
                        codes.add(
                            DiagnosticTroubleCode(
                                code = parsedCode,
                                description = description,
                                type = type,
                                subsystem = subsystem
                            )
                        )
                    }
                }
            }
            codes
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun decodeDtcHex(hex: String): String {
        val a = hex.substring(0, 2).toInt(16)
        val b = hex.substring(2, 4).toInt(16)

        val typeVal = a shr BluetoothConstants.DTC_CATEGORY_BIT_SHIFT
        val char1 = when (typeVal) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            3 -> 'U'
            else -> 'P'
        }

        val char2 = ((a shr BluetoothConstants.DTC_CHAR2_SHIFT) and BluetoothConstants.DTC_CHAR2_MASK).toString()
        val char3 = (a and 0xF).toString(16).uppercase()
        val char4 = (b shr 4).toString(16).uppercase()
        val char5 = (b and 0xF).toString(16).uppercase()

        return "$char1$char2$char3$char4$char5"
    }

    fun lookupDtcInfo(code: String): Pair<String, String> {
        val desc = SAE_J2012_DESCRIPTIONS[code] ?: fallbackDescription(code)
        val subsystem = classifySubsystem(code)
        return desc to subsystem
    }

    private fun classifySubsystem(code: String): String {
        if (code.length < 3) return "POWERTRAIN // GENERAL"
        return when (code[0]) {
            'P' -> when (code[2]) {
                '0', '1' -> "POWERTRAIN // FUEL & AIR"
                '2' -> "POWERTRAIN // INJECTION"
                '3' -> "POWERTRAIN // IGNITION"
                '4' -> "EMISSIONS // EXHAUST"
                '5' -> "POWERTRAIN // IDLE & SPEED"
                '6' -> "ECU // PROCESSOR"
                '7', '8' -> "POWERTRAIN // TRANSMISSION"
                else -> "POWERTRAIN // OEM"
            }
            'C' -> "CHASSIS // ABS & STABILITY"
            'B' -> "BODY // RESTRAINTS & CABIN"
            'U' -> "NETWORK // CAN BUS COMM"
            else -> "DIAGNOSTICS // GENERAL"
        }
    }

    private fun fallbackDescription(code: String): String = when (code.firstOrNull()) {
        'P' -> if (code.startsWith("P1") || code.startsWith("P3")) {
            "Manufacturer-Specific Powertrain Fault ($code)"
        } else {
            "SAE Powertrain Diagnostic Trouble Code ($code)"
        }
        'C' -> "Chassis / Brake / Stability Control Fault ($code)"
        'B' -> "Body / Supplemental Restraint Fault ($code)"
        'U' -> "CAN Network / Inter-Module Communication Fault ($code)"
        else -> "Unknown Diagnostic Trouble Code"
    }

    private val SAE_J2012_DESCRIPTIONS: Map<String, String> = mapOf(
        "P0010" to "Intake Camshaft Position Actuator Circuit/Open (Bank 1)",
        "P0011" to "Intake Camshaft Position Timing Over-Advanced (Bank 1)",
        "P0012" to "Intake Camshaft Position Timing Over-Retarded (Bank 1)",
        "P0016" to "Crankshaft/Camshaft Position Correlation (Bank 1 Sensor A)",
        "P0030" to "HO2S Heater Control Circuit (Bank 1 Sensor 1)",
        "P0087" to "Fuel Rail/System Pressure Too Low",
        "P0088" to "Fuel Rail/System Pressure Too High",
        "P0100" to "Mass or Volume Air Flow Sensor A Circuit",
        "P0101" to "Mass Air Flow (MAF) Sensor Circuit Range/Performance",
        "P0102" to "Mass Air Flow (MAF) Sensor Circuit Low Input",
        "P0103" to "Mass Air Flow (MAF) Sensor Circuit High Input",
        "P0106" to "Manifold Absolute Pressure/Barometric Pressure Circuit Range/Performance",
        "P0107" to "Manifold Absolute Pressure Sensor Low Input",
        "P0108" to "Manifold Absolute Pressure Sensor High Input",
        "P0112" to "Intake Air Temperature Sensor 1 Circuit Low",
        "P0113" to "Intake Air Temperature Sensor 1 Circuit High",
        "P0115" to "Engine Coolant Temperature Sensor 1 Circuit",
        "P0117" to "Engine Coolant Temperature Sensor 1 Circuit Low",
        "P0118" to "Engine Coolant Temperature Sensor 1 Circuit High",
        "P0120" to "Throttle/Pedal Position Sensor A Circuit",
        "P0121" to "Throttle/Pedal Position Sensor A Range/Performance",
        "P0122" to "Throttle/Pedal Position Sensor A Low Input",
        "P0123" to "Throttle/Pedal Position Sensor A High Input",
        "P0128" to "Coolant Thermostat Below Regulating Temperature",
        "P0130" to "O2 Sensor Circuit (Bank 1 Sensor 1)",
        "P0131" to "O2 Sensor Low Voltage (Bank 1 Sensor 1)",
        "P0132" to "O2 Sensor High Voltage (Bank 1 Sensor 1)",
        "P0133" to "O2 Sensor Circuit Slow Response (Bank 1 Sensor 1)",
        "P0134" to "O2 Sensor Circuit No Activity Detected (Bank 1 Sensor 1)",
        "P0135" to "O2 Sensor Heater Circuit (Bank 1 Sensor 1)",
        "P0136" to "O2 Sensor Circuit (Bank 1 Sensor 2)",
        "P0141" to "O2 Sensor Heater Circuit (Bank 1 Sensor 2)",
        "P0171" to "System Too Lean (Bank 1)",
        "P0172" to "System Too Rich (Bank 1)",
        "P0174" to "System Too Lean (Bank 2)",
        "P0175" to "System Too Rich (Bank 2)",
        "P0191" to "Fuel Rail Pressure Sensor A Circuit Range/Performance",
        "P0201" to "Injector Circuit/Open - Cylinder 1",
        "P0202" to "Injector Circuit/Open - Cylinder 2",
        "P0203" to "Injector Circuit/Open - Cylinder 3",
        "P0204" to "Injector Circuit/Open - Cylinder 4",
        "P0217" to "Engine Coolant Over Temperature Condition",
        "P0234" to "Turbocharger/Supercharger Overboost Condition",
        "P0299" to "Turbocharger/Supercharger Underboost Condition",
        "P0300" to "Random/Multiple Cylinder Misfire Detected",
        "P0301" to "Cylinder 1 Misfire Detected",
        "P0302" to "Cylinder 2 Misfire Detected",
        "P0303" to "Cylinder 3 Misfire Detected",
        "P0304" to "Cylinder 4 Misfire Detected",
        "P0305" to "Cylinder 5 Misfire Detected",
        "P0306" to "Cylinder 6 Misfire Detected",
        "P0325" to "Knock Sensor 1 Circuit (Bank 1)",
        "P0335" to "Crankshaft Position Sensor A Circuit",
        "P0340" to "Camshaft Position Sensor A Circuit (Bank 1)",
        "P0401" to "Exhaust Gas Recirculation Flow Insufficient Detected",
        "P0402" to "Exhaust Gas Recirculation Flow Excessive Detected",
        "P0420" to "Catalyst System Efficiency Below Threshold (Bank 1)",
        "P0430" to "Catalyst System Efficiency Below Threshold (Bank 2)",
        "P0440" to "Evaporative Emission System",
        "P0441" to "Evaporative Emission System Incorrect Purge Flow",
        "P0442" to "Evaporative Emission System Leak Detected (Small Leak)",
        "P0455" to "Evaporative Emission System Leak Detected (Gross Leak)",
        "P0456" to "Evaporative Emission System Leak Detected (Very Small Leak)",
        "P0500" to "Vehicle Speed Sensor A",
        "P0505" to "Idle Air Control System",
        "P0506" to "Idle Air Control System RPM Lower Than Expected",
        "P0507" to "Idle Air Control System RPM Higher Than Expected",
        "P0562" to "System Voltage Low",
        "P0563" to "System Voltage High",
        "P0606" to "ECM/PCM Processor Fault",
        "P0700" to "Transmission Control System (MIL Request)",
        "P0730" to "Incorrect Gear Ratio",
        "P2096" to "Post Catalyst Fuel Trim System Too Lean (Bank 1)",
        "P2135" to "Throttle/Pedal Position Sensor/Switch A/B Voltage Correlation",
        "P2187" to "System Too Lean at Idle (Bank 1)",
        "P2188" to "System Too Rich at Idle (Bank 1)",
        "P2270" to "O2 Sensor Signal Biased/Stuck Lean (Bank 1 Sensor 2)",
        "C0031" to "Left Front Wheel Speed Sensor",
        "C0034" to "Right Front Wheel Speed Sensor",
        "C0300" to "Rear Speed Sensor Malfunction",
        "C0562" to "ABS/ESC System Voltage Low",
        "B0001" to "Driver Frontal Stage 1 Deployment Control",
        "U0001" to "High Speed CAN Communication Bus",
        "U0100" to "Lost Communication with ECM/PCM A",
        "U0101" to "Lost Communication with TCM",
        "U0121" to "Lost Communication with Anti-Lock Brake System (ABS) Control Module",
        "U0140" to "Lost Communication with Body Control Module (BCM)",
        "U0151" to "Lost Communication with Restraints Control Module",
        "U0155" to "Lost Communication with Instrument Panel Cluster (IPC)"
    )
}
