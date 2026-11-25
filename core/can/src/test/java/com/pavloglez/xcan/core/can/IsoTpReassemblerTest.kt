package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.CanFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class IsoTpReassemblerTest {

    private fun frame(id: Int, tsUs: Long, vararg bytes: Int): CanFrame =
        CanFrame(tsUs, id, isExtended = false, data = bytes.map { it.toByte() })

    @Test
    fun `reassembles single frame immediately`() {
        val reassembler = IsoTpReassembler()
        val msg = reassembler.onFrame(frame(0x7E8, 1_000L, 0x03, 0x7E, 0x00, 0x55, 0x55))
        assertNotNull(msg)
        assertEquals(listOf(0x7E.toByte(), 0x00.toByte(), 0x55.toByte()), msg?.payload)
    }

    @Test
    fun `reassembles multi-frame VIN response across First and Consecutive frames`() {
        val reassembler = IsoTpReassembler()
        // 20 bytes: 62 F1 90 + "1HGCM82633A004352" (17 chars)
        val vin = "1HGCM82633A004352".toByteArray(Charsets.US_ASCII)
        val full = listOf(0x62.toByte(), 0xF1.toByte(), 0x90.toByte()) + vin.toList()
        assertEquals(20, full.size)

        // FF: 10 14 + first 6 bytes
        val ffBytes = listOf(0x10.toByte(), 0x14.toByte()) + full.subList(0, 6)
        assertNull(reassembler.onFrame(CanFrame(10_000L, 0x7E8, false, ffBytes)))

        // CF1: 21 + next 7 bytes (6..12)
        val cf1Bytes = listOf(0x21.toByte()) + full.subList(6, 13)
        assertNull(reassembler.onFrame(CanFrame(20_000L, 0x7E8, false, cf1Bytes)))

        // CF2: 22 + last 7 bytes (13..19)
        val cf2Bytes = listOf(0x22.toByte()) + full.subList(13, 20)
        val completed = reassembler.onFrame(CanFrame(30_000L, 0x7E8, false, cf2Bytes))

        assertNotNull(completed)
        assertEquals(full, completed?.payload)
    }

    @Test
    fun `handles sequence number wrap from 0xF to 0x0`() {
        val reassembler = IsoTpReassembler()
        // Need 17 consecutive frames -> 6 + 17*7 = 125 bytes
        val expected = List(125) { (it and 0xFF).toByte() }
        val ff = listOf(0x10.toByte(), 125.toByte()) + expected.subList(0, 6)
        assertNull(reassembler.onFrame(CanFrame(1_000L, 0x7E8, false, ff)))

        var offset = 6
        var seq = 1
        var ts = 2_000L
        var completed: IsoTpMessage? = null
        while (offset < expected.size) {
            val end = minOf(offset + 7, expected.size)
            val cf = listOf((0x20 or (seq and 0x0F)).toByte()) + expected.subList(offset, end)
            completed = reassembler.onFrame(CanFrame(ts, 0x7E8, false, cf))
            offset = end
            seq = (seq + 1) and 0x0F
            ts += 1_000L
        }
        assertNotNull(completed)
        assertEquals(expected, completed?.payload)
    }

    @Test
    fun `evicts stale sessions after N_Cr timeout`() {
        val reassembler = IsoTpReassembler(consecutiveFrameTimeoutUs = 500_000L)
        assertNull(reassembler.onFrame(frame(0x7E8, 1_000L, 0x10, 0x14, 0x62, 0xF1, 0x90, 0x31, 0x48, 0x47)))
        assertEquals(1, reassembler.activeSessionCount())

        // Arrives 600ms later -> timed out
        assertNull(reassembler.onFrame(frame(0x7E8, 601_000L, 0x21, 0x43, 0x4D, 0x38, 0x32, 0x36, 0x33, 0x33)))
        assertEquals(0, reassembler.activeSessionCount())
    }
}
