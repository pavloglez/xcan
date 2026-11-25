package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.MonitorState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessAndFreezeFrameParserTest {

    @Test
    fun `parse spark ignition Mode 0101 readiness with MIL active and 2 DTCs`() {
        // A = 0x82 (MIL ON + 2 DTCs)
        // B = 0x07 (Misfire, Fuel, Components supported & all complete)
        // C = 0xA5 (Catalyst[0], Evap[2], O2[5], EGR[7] supported)
        // D = 0x01 (Catalyst[0] incomplete, others complete)
        val status = ReadinessParser.parse("41 01 82 07 A5 01")
        assertNotNull(status)
        assertTrue(status?.milOn == true)
        assertEquals(2, status?.ecuDtcCount)
        assertEquals(7, status?.supportedCount)
        assertEquals(6, status?.readyCount)
        val catalyst = status?.monitors?.first { it.id == "CATALYST" }
        assertEquals(MonitorState.INCOMPLETE, catalyst?.state)
    }

    @Test
    fun `parse Mode 02 freeze frame trigger DTC and sensor snapshots`() {
        assertEquals("P0171", FreezeFrameParser.parseTriggerDtc("42 02 00 01 71"))
        // RPM: 0x21 0x70 -> (33*256 + 112)/4 = 2140 RPM
        assertEquals(2140f, FreezeFrameParser.parsePidValue("42 0C 00 21 70", "0C") ?: 0f, 0.1f)
        // Speed: 0x3A -> 58 km/h
        assertEquals(58f, FreezeFrameParser.parsePidValue("42 0D 00 3A", "0D") ?: 0f, 0.1f)
        // Coolant: 0x80 -> 128 - 40 = 88 C
        assertEquals(88f, FreezeFrameParser.parsePidValue("42 05 00 80", "05") ?: 0f, 0.1f)
    }

    @Test
    fun `expanded SAE J2012 catalog resolves P0171 and subsystem`() {
        val (desc, subsystem) = DtcParser.lookupDtcInfo("P0171")
        assertEquals("System Too Lean (Bank 1)", desc)
        assertEquals("POWERTRAIN // FUEL & AIR", subsystem)
    }
}
