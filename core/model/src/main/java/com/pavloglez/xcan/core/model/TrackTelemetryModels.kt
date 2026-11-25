package com.pavloglez.xcan.core.model

import kotlinx.coroutines.flow.Flow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoFix(
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float? = null,
    val bearingDeg: Float? = null,
    val accuracyMeters: Float? = null,
    val timestampMs: Long = 0L
) {
    val speedKmh: Float? get() = speedMps?.let { it * 3.6f }
}

data class MotionReading(
    val lateralG: Float = 0f,
    val longitudinalG: Float = 0f,
    val combinedG: Float = 0f
)

interface LocationTelemetrySource {
    fun observeLocations(): Flow<GeoFix?>
}

interface MotionSensorSource {
    fun observeMotion(): Flow<MotionReading?>
}

data class LapRecord(
    val lapNumber: Int,
    val durationMs: Long,
    val maxSpeedKmh: Float
)

data class TrackSessionState(
    val isActive: Boolean = false,
    val sessionStartMs: Long? = null,
    val currentLapStartMs: Long? = null,
    val currentLapNumber: Int = 1,
    val completedLaps: List<LapRecord> = emptyList(),
    val bestLapMs: Long? = null,
    val lastLapDeltaMs: Long? = null,
    val startFinishGate: GeoFix? = null,
    val maxSpeedKmh: Float = 0f,
    val peakRpm: Float = 0f
)

/**
 * Pure reducer for Track Mode lap timing, GPS Start/Finish gate crossings, and delta splits.
 */
object TrackSessionTracker {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val GATE_RADIUS_METERS = 25.0
    private const val MAX_HEADING_DIFF_DEG = 55f
    private const val MIN_LAP_DURATION_MS = 15_000L

    fun start(nowMs: Long): TrackSessionState = TrackSessionState(
        isActive = true,
        sessionStartMs = nowMs,
        currentLapStartMs = nowMs,
        currentLapNumber = 1
    )

    fun stop(state: TrackSessionState): TrackSessionState = state.copy(
        isActive = false
    )

    fun onTelemetry(
        state: TrackSessionState,
        speedKmh: Float?,
        rpm: Float?,
        geoFix: GeoFix?,
        nowMs: Long
    ): TrackSessionState {
        if (!state.isActive) return state

        val updatedMaxSpeed = maxOf(state.maxSpeedKmh, speedKmh ?: 0f)
        val updatedPeakRpm = maxOf(state.peakRpm, rpm ?: 0f)
        var next = state.copy(maxSpeedKmh = updatedMaxSpeed, peakRpm = updatedPeakRpm)

        val gate = next.startFinishGate
        val lapStart = next.currentLapStartMs ?: nowMs
        if (gate != null && geoFix != null && (nowMs - lapStart) >= MIN_LAP_DURATION_MS) {
            val dist = distanceMeters(gate.latitude, gate.longitude, geoFix.latitude, geoFix.longitude)
            val headingAligned = if (gate.bearingDeg != null && geoFix.bearingDeg != null) {
                angularDifferenceDeg(gate.bearingDeg, geoFix.bearingDeg) <= MAX_HEADING_DIFF_DEG
            } else {
                true
            }
            if (dist <= GATE_RADIUS_METERS && headingAligned) {
                next = completeLap(next, nowMs)
            }
        }
        return next
    }

    fun markLap(state: TrackSessionState, geoFix: GeoFix?, nowMs: Long): TrackSessionState {
        val activeState = if (state.isActive) state else start(nowMs)
        if (activeState.startFinishGate == null && activeState.completedLaps.isEmpty()) {
            val lapStart = activeState.currentLapStartMs ?: nowMs
            return if (nowMs - lapStart < 2_000L) {
                activeState.copy(startFinishGate = geoFix, currentLapStartMs = nowMs)
            } else {
                completeLap(activeState.copy(startFinishGate = geoFix), nowMs)
            }
        }
        return completeLap(activeState, nowMs)
    }

    private fun completeLap(state: TrackSessionState, nowMs: Long): TrackSessionState {
        val lapStart = state.currentLapStartMs ?: nowMs
        val durationMs = (nowMs - lapStart).coerceAtLeast(1L)
        val previousBest = state.bestLapMs
        val deltaMs = previousBest?.let { durationMs - it }
        val newBest = if (previousBest == null) durationMs else minOf(previousBest, durationMs)
        val record = LapRecord(
            lapNumber = state.currentLapNumber,
            durationMs = durationMs,
            maxSpeedKmh = state.maxSpeedKmh
        )
        return state.copy(
            currentLapStartMs = nowMs,
            currentLapNumber = state.currentLapNumber + 1,
            completedLaps = state.completedLaps + record,
            bestLapMs = newBest,
            lastLapDeltaMs = deltaMs
        )
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_METERS * c
    }

    private fun angularDifferenceDeg(a: Float, b: Float): Float {
        val diff = abs(a - b) % 360f
        return if (diff > 180f) 360f - diff else diff
    }
}

/**
 * Resolves current transmission gear using SAE J1979 PID 01A4 when available,
 * falling back to speed-to-RPM ratio bands (km/h per 1,000 RPM) for standard 6-speed ratios.
 */
object GearEstimator {
    private val kmhPer1000RpmBands = listOf(
        11.5f to 1,
        19.5f to 2,
        27.0f to 3,
        34.5f to 4,
        42.5f to 5
    )

    fun estimateGear(actualGearPid: Float?, speedKmh: Float?, rpm: Float?): String {
        if (actualGearPid != null && actualGearPid >= 1f && actualGearPid <= 10f) {
            return actualGearPid.toInt().toString()
        }
        if (speedKmh == null || rpm == null) return "--"
        if (speedKmh < 3f) return "N"
        if (rpm < 500f) return "--"

        val kmhPerThousandRpm = (speedKmh / rpm) * 1000f
        if (kmhPerThousandRpm < 4f) return "N"
        for ((upperBound, gear) in kmhPer1000RpmBands) {
            if (kmhPerThousandRpm <= upperBound) {
                return gear.toString()
            }
        }
        return "6"
    }
}
