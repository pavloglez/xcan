package com.pavloglez.xcan.core.bluetooth.internal.virtual

import com.pavloglez.xcan.core.bluetooth.VirtualTelemetryProvider
import com.pavloglez.xcan.core.can.UdsCodec
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.GeoFix
import com.pavloglez.xcan.core.model.MotionReading
import com.pavloglez.xcan.core.model.StandardPid
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class VirtualEcuDescriptor(
    val requestId11: Int,
    val responseId11: Int,
    val targetAddr29: Int,
    val name: String,
    val respondsToBroadcastObd: Boolean,
    val vin: String? = null,
    val partNumber: String,
    val softwareVersion: String,
    val ownsPowertrainDtcs: Boolean = false
) {
    val requestId29: Int get() = 0x18DA00F1 or (targetAddr29 shl 8)
    val responseId29: Int get() = 0x18DAF100 or targetAddr29
}

internal data class VirtualTelemetrySnapshot(
    val timestampMs: Long,
    val phaseSec: Double,
    val pidValues: Map<StandardPid, Float>,
    val geoFix: GeoFix,
    val motion: MotionReading
)

/**
 * Deterministic 60-second looping vehicle physics, diagnostics, CAN/UDS ECU topology,
 * and closed-circuit GPS/G-force simulator.
 *
 * Injected via Provider<VirtualVehicleEngine> for testability.
 * Tests can call the primary constructor with custom clockMs.
 */
class VirtualVehicleEngine(
    private val dispatcherProvider: DispatcherProvider,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : VirtualTelemetryProvider {

    private val _isActive = MutableStateFlow(false)
    override val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val sessionStartMs = AtomicLong(0L)
    private val faultsCleared = AtomicBoolean(false)

    internal val ecus: List<VirtualEcuDescriptor> = listOf(
        VirtualEcuDescriptor(
            requestId11 = 0x7E0,
            responseId11 = 0x7E8,
            targetAddr29 = 0x10,
            name = "Engine Control Module (ECM)",
            respondsToBroadcastObd = true,
            vin = VIRTUAL_VIN,
            partNumber = "PYFA-18881-E",
            softwareVersion = "SW-XCAN-26.4",
            ownsPowertrainDtcs = true
        ),
        VirtualEcuDescriptor(
            requestId11 = 0x7E1,
            responseId11 = 0x7E9,
            targetAddr29 = 0x18,
            name = "Transmission Control Module (TCM)",
            respondsToBroadcastObd = true,
            vin = VIRTUAL_VIN,
            partNumber = "FW6A-21-030B",
            softwareVersion = "TCM-06.12"
        ),
        VirtualEcuDescriptor(
            requestId11 = 0x760,
            responseId11 = 0x768,
            targetAddr29 = 0x28,
            name = "ABS / Stability Control",
            respondsToBroadcastObd = false,
            partNumber = "BDEL-43-7A0",
            softwareVersion = "ABS-14.2"
        ),
        VirtualEcuDescriptor(
            requestId11 = 0x720,
            responseId11 = 0x728,
            targetAddr29 = 0x60,
            name = "Instrument Cluster (IPC)",
            respondsToBroadcastObd = false,
            partNumber = "BCKA-55-430",
            softwareVersion = "IPC-09.8"
        ),
        VirtualEcuDescriptor(
            requestId11 = 0x730,
            responseId11 = 0x738,
            targetAddr29 = 0x40,
            name = "Body Control Module (BCM)",
            respondsToBroadcastObd = false,
            vin = VIRTUAL_VIN,
            partNumber = "BDGF-67-560",
            softwareVersion = "BCM-11.0"
        ),
        VirtualEcuDescriptor(
            requestId11 = 0x740,
            responseId11 = 0x748,
            targetAddr29 = 0x58,
            name = "SRS Airbag Controller",
            respondsToBroadcastObd = false,
            partNumber = "B0L6-57-K30",
            softwareVersion = "SRS-03.1"
        )
    )

    internal fun startSession(nowMs: Long = clockMs()) {
        sessionStartMs.set(nowMs)
        faultsCleared.set(false)
        _isActive.value = true
    }

    internal fun stopSession() {
        _isActive.value = false
    }

    internal fun clearFaults() {
        faultsCleared.set(true)
    }

    internal fun isFaultsCleared(): Boolean = faultsCleared.get()

    internal fun storedDtcs(): List<String> =
        if (faultsCleared.get()) emptyList() else DEFAULT_STORED_DTCS

    internal fun pendingDtcs(): List<String> =
        if (faultsCleared.get()) emptyList() else DEFAULT_PENDING_DTCS

    // SAE J1979 Mode 0A permanent codes persist across scan-tool Mode 04 clears
    internal fun permanentDtcs(): List<String> = DEFAULT_PERMANENT_DTCS

    internal fun encodeReadinessHex(): String {
        val stored = storedDtcs()
        return PidEncoder.encodeReadiness(
            milOn = stored.isNotEmpty(),
            dtcCount = stored.size,
            clearedRecently = faultsCleared.get()
        )
    }

    internal fun encodeFreezeFrameResponse(commandUpper: String): String {
        if (faultsCleared.get()) return "NO DATA"
        return when (commandUpper) {
            "020200", "0202" -> PidEncoder.encodeMode02TriggerDtc(FREEZE_TRIGGER_DTC)
            "020C00", "020C" -> PidEncoder.encodeMode02(StandardPid.ENGINE_RPM, 3_120f)
            "020D00", "020D" -> PidEncoder.encodeMode02(StandardPid.VEHICLE_SPEED, 88f)
            "020600", "0206" -> PidEncoder.encodeMode02(StandardPid.SHORT_TERM_FUEL_TRIM_B1, 11.7f)
            "020500", "0205" -> PidEncoder.encodeMode02(StandardPid.COOLANT_TEMP, 92f)
            "020400", "0204" -> PidEncoder.encodeMode02(StandardPid.ENGINE_LOAD, 54.1f)
            "021000", "0210" -> PidEncoder.encodeMode02(StandardPid.MAF_AIR_FLOW, 28.4f)
            else -> "NO DATA"
        }
    }

    internal fun buildUdsDidPayload(ecu: VirtualEcuDescriptor, did: Int): ByteArray? {
        val ascii: String? = when (did) {
            UdsCodec.DID_VIN -> ecu.vin ?: VIRTUAL_VIN
            UdsCodec.DID_PART_NUMBER -> ecu.partNumber
            UdsCodec.DID_SYSTEM_SUPPLIER_SW, UdsCodec.DID_ECU_SW_NUMBER -> ecu.softwareVersion
            UdsCodec.DID_ACTIVE_DIAG_SESSION -> return byteArrayOf(
                0x62,
                ((did ushr 8) and 0xFF).toByte(),
                (did and 0xFF).toByte(),
                0x01
            )
            else -> null
        }
        val textBytes = ascii?.toByteArray(Charsets.US_ASCII) ?: return null
        val out = ByteArray(3 + textBytes.size)
        out[0] = 0x62
        out[1] = ((did ushr 8) and 0xFF).toByte()
        out[2] = (did and 0xFF).toByte()
        textBytes.copyInto(out, destinationOffset = 3)
        return out
    }

    internal fun buildUdsDtcReportPayload(ecu: VirtualEcuDescriptor): ByteArray {
        if (!ecu.ownsPowertrainDtcs || faultsCleared.get()) {
            return byteArrayOf(0x59, 0x02, 0xFF.toByte())
        }
        // 59 02 FF + [P0171 confirmed (0x08)] + [P0420 confirmed (0x08)] + [P0302 pending (0x04)]
        return byteArrayOf(
            0x59, 0x02, 0xFF.toByte(),
            0x01, 0x71, 0x00, 0x08,
            0x04, 0x20, 0x00, 0x08,
            0x03, 0x02, 0x00, 0x04
        )
    }

    internal fun sampleSnapshot(nowMs: Long = clockMs()): VirtualTelemetrySnapshot {
        val start = sessionStartMs.get().let { if (it == 0L) nowMs else it }
        val elapsedSec = ((nowMs - start).coerceAtLeast(0L)) / 1000.0
        val phaseSec = elapsedSec % CYCLE_DURATION_SEC

        val speedKmh = speedProfileKmh(phaseSec)
        val dt = 0.05
        val speedPrev = speedProfileKmh((phaseSec - dt + CYCLE_DURATION_SEC) % CYCLE_DURATION_SEC)
        val speedNext = speedProfileKmh((phaseSec + dt) % CYCLE_DURATION_SEC)
        val accelKmhPerSec = (speedNext - speedPrev) / (2.0 * dt)
        val accelMps2 = (accelKmhPerSec / 3.6).toFloat()

        val isSportPull = phaseSec in 30.0..42.0
        val isBrakingZone = phaseSec in 42.0..53.0

        val gear = resolveGear(speedKmh, isSportPull)
        val rpm = computeRpm(speedKmh, gear, phaseSec, isBrakingZone)

        val throttle = computeThrottle(speedKmh, accelMps2, isSportPull, isBrakingZone)
        val load = computeEngineLoad(throttle, rpm, speedKmh, accelMps2)
        val mapKpa = (24f + (load * 0.78f)).coerceIn(22f, 102f)
        val mafGps = ((rpm / 1000f) * (mapKpa / 100f) * 22.5f).coerceIn(2.8f, 152f)

        val thermalFactor = thermalEnvelope(phaseSec)
        val coolantC = 88f + (7.5f * thermalFactor)
        val oilTempC = 94f + (13.5f * thermalFactor)
        val ambientC = 22f
        val intakeC = (ambientC + 6f + (8f * (1f - (speedKmh / 165f).coerceIn(0f, 1f))) + (4f * thermalFactor))
            .coerceIn(24f, 42f)

        val timingAdvanceDeg = (14f + (rpm / 6500f) * 22f - (load / 100f) * 10f).coerceIn(6f, 38f)
        val stftPct = (sin(elapsedSec * 1.7) * 2.8 + cos(elapsedSec * 0.6) * 1.1).toFloat()
        val ltftPct = (1.6 + sin(elapsedSec * 0.08) * 0.4).toFloat()

        val lambda = when {
            isSportPull && throttle > 75f -> 0.88f
            isBrakingZone && speedKmh > 20f -> 1.07f
            else -> (1.00f + (sin(elapsedSec * 2.1).toFloat() * 0.012f))
        }

        val voltage = if (rpm > 950f) {
            14.15f + (sin(elapsedSec * 3.1).toFloat() * 0.08f)
        } else {
            13.92f + (sin(elapsedSec * 1.9).toFloat() * 0.05f)
        }

        val completedCycles = (elapsedSec / CYCLE_DURATION_SEC).toLong()
        val partialCycleDistKm = integrateDistanceKm(phaseSec)
        val totalDistKm = (completedCycles * FULL_CYCLE_DISTANCE_KM) + partialCycleDistKm
        val odometerKm = BASE_ODOMETER_KM + totalDistKm.toFloat()
        val fuelLevelPct = (74.5f - (totalDistKm.toFloat() * 0.09f)).coerceIn(12f, 100f)
        val runTimeSec = elapsedSec.toFloat().coerceIn(0f, 65_535f)

        val lateralG = computeLateralG(phaseSec, speedKmh)
        val longitudinalG = (accelMps2 / STANDARD_GRAVITY).coerceIn(-1.2f, 1.2f)
        val combinedG = sqrt((lateralG * lateralG) + (longitudinalG * longitudinalG))

        val geoFix = computeCircuitGeoFix(
            progressFraction = (partialCycleDistKm / FULL_CYCLE_DISTANCE_KM).coerceIn(0.0, 1.0),
            speedKmh = speedKmh,
            timestampMs = nowMs
        )

        val pidValues = mapOf(
            StandardPid.ENGINE_LOAD to load,
            StandardPid.COOLANT_TEMP to coolantC,
            StandardPid.SHORT_TERM_FUEL_TRIM_B1 to stftPct,
            StandardPid.LONG_TERM_FUEL_TRIM_B1 to ltftPct,
            StandardPid.INTAKE_PRESSURE to mapKpa,
            StandardPid.ENGINE_RPM to rpm,
            StandardPid.VEHICLE_SPEED to speedKmh,
            StandardPid.TIMING_ADVANCE to timingAdvanceDeg,
            StandardPid.INTAKE_TEMP to intakeC,
            StandardPid.MAF_AIR_FLOW to mafGps,
            StandardPid.THROTTLE_POSITION to throttle,
            StandardPid.RUN_TIME to runTimeSec,
            StandardPid.FUEL_LEVEL to fuelLevelPct,
            StandardPid.BAROMETRIC_PRESSURE to 101f,
            StandardPid.CONTROL_MODULE_VOLTAGE to voltage,
            StandardPid.COMMANDED_EQUIV_RATIO to lambda,
            StandardPid.AMBIENT_AIR_TEMP to ambientC,
            StandardPid.ENGINE_OIL_TEMP to oilTempC,
            StandardPid.ACTUAL_GEAR to gear.toFloat(),
            StandardPid.ODOMETER to odometerKm
        )

        return VirtualTelemetrySnapshot(
            timestampMs = nowMs,
            phaseSec = phaseSec,
            pidValues = pidValues,
            geoFix = geoFix,
            motion = MotionReading(
                lateralG = lateralG,
                longitudinalG = longitudinalG,
                combinedG = combinedG
            )
        )
    }

    override fun observeGeoFixes(): Flow<GeoFix> = flow {
        while (currentCoroutineContext().isActive) {
            emit(sampleSnapshot().geoFix)
            delay(GEO_EMIT_INTERVAL_MS)
        }
    }.flowOn(dispatcherProvider.default)

    override fun observeMotionReadings(): Flow<MotionReading> = flow {
        while (currentCoroutineContext().isActive) {
            emit(sampleSnapshot().motion)
            delay(MOTION_EMIT_INTERVAL_MS)
        }
    }.flowOn(dispatcherProvider.default)

    private fun speedProfileKmh(t: Double): Float {
        for (i in 0 until SPEED_WAYPOINTS.lastIndex) {
            val (t0, v0) = SPEED_WAYPOINTS[i]
            val (t1, v1) = SPEED_WAYPOINTS[i + 1]
            if (t >= t0 && t <= t1) {
                val u = if (t1 > t0) (t - t0) / (t1 - t0) else 0.0
                return cosineLerp(v0, v1, u).toFloat().coerceAtLeast(0f)
            }
        }
        return 0f
    }

    private fun resolveGear(speedKmh: Float, isSportPull: Boolean): Int {
        if (speedKmh < 1.5f) return 0
        return if (isSportPull) {
            when {
                speedKmh < 42f -> 1
                speedKmh < 74f -> 2
                speedKmh < 108f -> 3
                speedKmh < 142f -> 4
                else -> 5
            }
        } else {
            when {
                speedKmh < 26f -> 1
                speedKmh < 48f -> 2
                speedKmh < 70f -> 3
                speedKmh < 90f -> 4
                speedKmh < 103f -> 5
                else -> 6
            }
        }
    }

    private fun computeRpm(
        speedKmh: Float,
        gear: Int,
        phaseSec: Double,
        isBrakingZone: Boolean
    ): Float {
        if (gear == 0 || speedKmh < 1.5f) {
            val idleRipple = (sin(phaseSec * 3.4) * 18.0 + cos(phaseSec * 5.1) * 7.0).toFloat()
            return (825f + idleRipple).coerceIn(780f, 880f)
        }
        val kmhPer1000Rpm = when (gear) {
            1 -> 9.2f
            2 -> 16.0f
            3 -> 22.8f
            4 -> 30.2f
            5 -> 37.5f
            else -> 43.2f
        }
        val baseRpm = (speedKmh / kmhPer1000Rpm) * 1000f
        val blip = if (isBrakingZone) {
            (sin(phaseSec * 2.6).coerceAtLeast(0.0) * 320.0).toFloat()
        } else {
            0f
        }
        return (baseRpm + blip).coerceIn(1_100f, 6_850f)
    }

    private fun computeThrottle(
        speedKmh: Float,
        accelMps2: Float,
        isSportPull: Boolean,
        isBrakingZone: Boolean
    ): Float {
        if (speedKmh < 1.5f) return 11.8f
        if (isBrakingZone && accelMps2 < -0.4f) return 10.5f
        if (isSportPull && accelMps2 > 0.2f) {
            return (78f + accelMps2 * 10f).coerceIn(76f, 96f)
        }
        val cruisePedal = 14f + (speedKmh * 0.14f)
        val accelPedal = accelMps2 * 16f
        return (cruisePedal + accelPedal).coerceIn(11f, 96f)
    }

    private fun computeEngineLoad(
        throttle: Float,
        rpm: Float,
        speedKmh: Float,
        accelMps2: Float
    ): Float {
        if (speedKmh < 1.5f) return 18.2f
        val raw = (throttle * 0.85f) + (rpm / 6800f) * 12f + (accelMps2 * 6f)
        return raw.coerceIn(14f, 97f)
    }

    private fun thermalEnvelope(phaseSec: Double): Float {
        return when {
            phaseSec < 19.0 -> (phaseSec / 19.0 * 0.25).toFloat()
            phaseSec < 42.0 -> (0.25 + ((phaseSec - 19.0) / 23.0) * 0.75).toFloat()
            else -> ((1.0 - ((phaseSec - 42.0) / 18.0)).coerceIn(0.0, 1.0)).toFloat()
        }
    }

    private fun computeLateralG(phaseSec: Double, speedKmh: Float): Float {
        if (speedKmh < 8f) return 0f
        return when {
            // Sweeping highway S-bend
            phaseSec in 21.0..29.0 -> (sin((phaseSec - 21.0) / 8.0 * 2.0 * PI) * 0.28).toFloat()
            // High-speed chicane + braking corner apex
            phaseSec in 41.0..50.0 -> (sin((phaseSec - 41.0) / 9.0 * PI) * 0.82).toFloat()
            else -> (sin(phaseSec * 0.4) * 0.06).toFloat()
        }
    }

    private fun integrateDistanceKm(upToSec: Double): Double {
        val steps = (upToSec / 0.25).toInt().coerceAtLeast(0)
        var distHoursKm = 0.0
        for (i in 0 until steps) {
            val tMid = (i + 0.5) * 0.25
            distHoursKm += speedProfileKmh(tMid) * (0.25 / 3600.0)
        }
        val remainder = upToSec - (steps * 0.25)
        if (remainder > 0.0) {
            distHoursKm += speedProfileKmh(upToSec - remainder * 0.5) * (remainder / 3600.0)
        }
        return distHoursKm
    }

    private fun computeCircuitGeoFix(
        progressFraction: Double,
        speedKmh: Float,
        timestampMs: Long
    ): GeoFix {
        val theta = progressFraction * 2.0 * PI
        // Closed oval circuit (~260m E-W, ~160m N-S) so t=0 and t=1 meet at the exact start/finish gate
        val eastMeters = CIRCUIT_RADIUS_X_M * sin(theta)
        val northMeters = CIRCUIT_RADIUS_Y_M * (1.0 - cos(theta))

        val lat = CIRCUIT_START_LAT + (northMeters / METERS_PER_DEG_LAT)
        val lon = CIRCUIT_START_LON + (eastMeters / METERS_PER_DEG_LON)

        val dEast = CIRCUIT_RADIUS_X_M * cos(theta)
        val dNorth = CIRCUIT_RADIUS_Y_M * sin(theta)
        val bearingRad = atan2(dEast, dNorth)
        val bearingDeg = ((Math.toDegrees(bearingRad) + 360.0) % 360.0).toFloat()

        return GeoFix(
            latitude = lat,
            longitude = lon,
            speedMps = speedKmh / 3.6f,
            bearingDeg = bearingDeg,
            accuracyMeters = 3.2f,
            timestampMs = timestampMs
        )
    }

    private fun cosineLerp(a: Double, b: Double, t: Double): Double {
        val clamped = t.coerceIn(0.0, 1.0)
        val mu = (1.0 - cos(clamped * PI)) * 0.5
        return a * (1.0 - mu) + b * mu
    }

    private val FULL_CYCLE_DISTANCE_KM: Double by lazy {
        integrateDistanceKm(CYCLE_DURATION_SEC)
    }

    companion object {
        const val CYCLE_DURATION_SEC = 60.0
        const val VIRTUAL_VIN = "JM1BPAMM5K1104829"
        const val BASE_ODOMETER_KM = 42_815.4f
        const val FREEZE_TRIGGER_DTC = "P0171"

        private val DEFAULT_STORED_DTCS = listOf("P0171", "P0420")
        private val DEFAULT_PENDING_DTCS = listOf("P0302")
        private val DEFAULT_PERMANENT_DTCS = listOf("P0420")

        private const val STANDARD_GRAVITY = 9.80665f
        private const val GEO_EMIT_INTERVAL_MS = 200L
        private const val MOTION_EMIT_INTERVAL_MS = 80L

        // Reference start/finish gate coordinates (WeatherTech Raceway Laguna Seca start straight)
        private const val CIRCUIT_START_LAT = 36.58440
        private const val CIRCUIT_START_LON = -121.75330
        private const val CIRCUIT_RADIUS_X_M = 250.0
        private const val CIRCUIT_RADIUS_Y_M = 165.0
        private const val METERS_PER_DEG_LAT = 111_320.0
        private const val METERS_PER_DEG_LON = 89_350.0

        private val SPEED_WAYPOINTS: List<Pair<Double, Double>> = listOf(
            0.0 to 0.0,
            7.0 to 0.0,
            11.0 to 30.0,
            15.0 to 54.0,
            19.0 to 76.0,
            23.0 to 104.0,
            27.0 to 108.0,
            30.0 to 102.0,
            34.0 to 134.0,
            40.0 to 162.0,
            42.0 to 148.0,
            48.0 to 58.0,
            53.0 to 0.0,
            60.0 to 0.0
        )
    }
}
