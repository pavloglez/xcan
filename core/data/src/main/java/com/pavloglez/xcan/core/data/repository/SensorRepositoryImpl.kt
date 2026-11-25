package com.pavloglez.xcan.core.data.repository

import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.model.SensorRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SensorRepositoryImpl @Inject constructor() : SensorRepository {

    private val standardSensors = listOf(
        ObdSensor(pid = "010C", displayName = "Engine RPM", unit = "RPM", expectedBytes = 2, formula = ObdConstants.FORMULA_RPM),
        ObdSensor(pid = "010D", displayName = "Vehicle Speed", unit = "KM/H", expectedBytes = 1, formula = ObdConstants.FORMULA_SINGLE_BYTE),
        ObdSensor(pid = "0104", displayName = "Engine Load", unit = "%", expectedBytes = 1, formula = ObdConstants.FORMULA_PERCENT),
        ObdSensor(pid = "0105", displayName = "Coolant Temp", unit = "°C", expectedBytes = 1, formula = ObdConstants.FORMULA_TEMP),
        ObdSensor(pid = "015C", displayName = "Engine Oil Temp", unit = "°C", expectedBytes = 1, formula = ObdConstants.FORMULA_TEMP),
        ObdSensor(pid = "010F", displayName = "Intake Air Temp", unit = "°C", expectedBytes = 1, formula = ObdConstants.FORMULA_TEMP),
        ObdSensor(pid = "0110", displayName = "MAF Air Flow Rate", unit = "g/s", expectedBytes = 2, formula = ObdConstants.FORMULA_MAF),
        ObdSensor(pid = "0111", displayName = "Throttle Position", unit = "%", expectedBytes = 1, formula = ObdConstants.FORMULA_PERCENT),
        ObdSensor(pid = "010B", displayName = "Intake Manifold Pressure", unit = "kPa", expectedBytes = 1, formula = ObdConstants.FORMULA_SINGLE_BYTE),
        ObdSensor(pid = "0106", displayName = "Short Term Fuel Trim B1", unit = "%", expectedBytes = 1, formula = ObdConstants.FORMULA_FUEL_TRIM),
        ObdSensor(pid = "0107", displayName = "Long Term Fuel Trim B1", unit = "%", expectedBytes = 1, formula = ObdConstants.FORMULA_FUEL_TRIM),
        ObdSensor(pid = "010E", displayName = "Timing Advance", unit = "°", expectedBytes = 1, formula = "(A/2)-64"),
        ObdSensor(pid = "011F", displayName = "Run Time", unit = "sec", expectedBytes = 2, formula = ObdConstants.FORMULA_TWO_BYTE),
        ObdSensor(pid = "012F", displayName = "Fuel Level", unit = "%", expectedBytes = 1, formula = ObdConstants.FORMULA_PERCENT),
        ObdSensor(pid = "0133", displayName = "Barometric Pressure", unit = "kPa", expectedBytes = 1, formula = ObdConstants.FORMULA_SINGLE_BYTE),
        ObdSensor(pid = "0142", displayName = "Control Module Voltage", unit = "V", expectedBytes = 2, formula = ObdConstants.FORMULA_VOLTAGE),
        ObdSensor(pid = "0144", displayName = "Commanded Equiv Ratio", unit = "λ", expectedBytes = 2, formula = ObdConstants.FORMULA_EQUIV_RATIO),
        ObdSensor(pid = "0146", displayName = "Ambient Air Temp", unit = "°C", expectedBytes = 1, formula = ObdConstants.FORMULA_TEMP),
        ObdSensor(pid = "01A4", displayName = "Actual Gear", unit = "gear", expectedBytes = 4, formula = ObdConstants.FORMULA_RAW),
        ObdSensor(pid = "01A6", displayName = "Odometer", unit = "km", expectedBytes = 4, formula = ObdConstants.FORMULA_ODOMETER)
    )

    private val customSensors = CopyOnWriteArrayList<ObdSensor>()
    private val _sensors = MutableStateFlow(standardSensors + customSensors)

    override fun getSensors(): Flow<List<ObdSensor>> = _sensors.asStateFlow()

    override suspend fun getSensorByPid(pid: String): ObdSensor = getSensorByPidSync(pid)

    override fun getSensorByPidSync(pid: String): ObdSensor {
        val allSensors = standardSensors + customSensors
        return allSensors.find { it.pid.equals(pid, ignoreCase = true) } ?: ObdSensor(
            pid = pid,
            displayName = "Unknown PID $pid",
            unit = "Raw",
            expectedBytes = ObdConstants.UNKNOWN_EXPECTED_BYTES,
            formula = ObdConstants.FORMULA_RAW
        )
    }

    override suspend fun saveSensor(sensor: ObdSensor) {
        val existing = customSensors.indexOfFirst { it.pid.equals(sensor.pid, ignoreCase = true) }
        if (existing != -1) {
            customSensors[existing] = sensor
        } else {
            customSensors.add(sensor)
        }
        _sensors.value = standardSensors + customSensors
    }
}
