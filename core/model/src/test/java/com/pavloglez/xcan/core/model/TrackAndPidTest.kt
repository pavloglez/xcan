package com.pavloglez.xcan.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackAndPidTest {

    @Test
    fun `control module voltage 0142 decodes millivolts to volts`() {
        // 0x37 0x78 = 14200 mV = 14.20 V
        val bytes = byteArrayOf(0x37, 0x78)
        assertEquals(14.2f, StandardPid.CONTROL_MODULE_VOLTAGE.decode(bytes), 0.01f)
    }

    @Test
    fun `short term fuel trim 0106 decodes signed percentage`() {
        // 128 -> 0%, 160 -> +25%
        assertEquals(0f, StandardPid.SHORT_TERM_FUEL_TRIM_B1.decode(byteArrayOf(128.toByte())), 0.01f)
        assertEquals(25f, StandardPid.SHORT_TERM_FUEL_TRIM_B1.decode(byteArrayOf(160.toByte())), 0.01f)
    }

    @Test
    fun `odometer 01A6 decodes unsigned 32-bit tenth-kilometers`() {
        // 1,920,150 -> 0x001D4C96 -> 192,015.0 km
        val bytes = byteArrayOf(0x00, 0x1D, 0x4C, 0x96.toByte())
        assertEquals(192015.0f, StandardPid.ODOMETER.decode(bytes), 0.1f)
    }

    @Test
    fun `gear estimator prefers PID 01A4 and falls back to ratio`() {
        assertEquals("4", GearEstimator.estimateGear(actualGearPid = 4f, speedKmh = 74f, rpm = 2480f))
        assertEquals("N", GearEstimator.estimateGear(actualGearPid = null, speedKmh = 0f, rpm = 800f))
        assertEquals("4", GearEstimator.estimateGear(actualGearPid = null, speedKmh = 74f, rpm = 2480f))
        assertEquals("--", GearEstimator.estimateGear(actualGearPid = null, speedKmh = null, rpm = null))
    }

    @Test
    fun `track session tracker records laps, best lap, and gps gate auto-split`() {
        val gate = GeoFix(latitude = 35.3717, longitude = 138.9268, bearingDeg = 90f, timestampMs = 1_000L)
        var state = TrackSessionTracker.start(nowMs = 1_000L)
        state = TrackSessionTracker.markLap(state, gate, nowMs = 1_500L)
        assertNotNull(state.startFinishGate)
        assertEquals(1, state.currentLapNumber)

        // Manual lap 1: 80.0s
        state = TrackSessionTracker.markLap(state, gate, nowMs = 81_500L)
        assertEquals(1, state.completedLaps.size)
        assertEquals(80_000L, state.bestLapMs)
        assertEquals(2, state.currentLapNumber)

        // GPS gate auto-crossing for lap 2 at +79.5s (-0.5s faster)
        val nearGate = GeoFix(latitude = 35.37175, longitude = 138.92685, bearingDeg = 95f, timestampMs = 161_000L)
        state = TrackSessionTracker.onTelemetry(state, speedKmh = 190f, rpm = 6120f, geoFix = nearGate, nowMs = 161_000L)
        assertEquals(2, state.completedLaps.size)
        assertEquals(79_500L, state.bestLapMs)
        assertEquals(-500L, state.lastLapDeltaMs)
        assertTrue(state.maxSpeedKmh >= 190f)
    }
}
