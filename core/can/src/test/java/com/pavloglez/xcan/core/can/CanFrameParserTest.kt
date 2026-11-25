package com.pavloglez.xcan.core.can

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanFrameParserTest {

    @Test
    fun `parses packed 11-bit frame without spaces or DLC`() {
        val result = CanFrameParser.parseLine("7E8064100BE3EB813", timestampUs = 1_000L)
        assertTrue(result is CanLineParseResult.Frame)
        val frame = (result as CanLineParseResult.Frame).frame
        assertEquals(0x7E8, frame.id)
        assertFalse(frame.isExtended)
        assertEquals(7, frame.dlc)
        assertEquals("06 41 00 BE 3E B8 13", frame.dataHex())
    }

    @Test
    fun `parses packed 29-bit extended frame without spaces`() {
        val result = CanFrameParser.parseLine("18DAF110037F2231", timestampUs = 2_000L)
        assertTrue(result is CanLineParseResult.Frame)
        val frame = (result as CanLineParseResult.Frame).frame
        assertEquals(0x18DAF110, frame.id)
        assertTrue(frame.isExtended)
        assertEquals(4, frame.dlc)
        assertEquals("03 7F 22 31", frame.dataHex())
    }

    @Test
    fun `parses spaced 11-bit and 29-bit frames`() {
        val r11 = CanFrameParser.parseLine("7E8 06 41 00 BE 3E B8 13", timestampUs = 3_000L)
        val f11 = (r11 as CanLineParseResult.Frame).frame
        assertEquals(0x7E8, f11.id)
        assertFalse(f11.isExtended)
        assertEquals("06 41 00 BE 3E B8 13", f11.dataHex())

        val r29 = CanFrameParser.parseLine("18 DA F1 10 03 7F 22 31", timestampUs = 4_000L)
        val f29 = (r29 as CanLineParseResult.Frame).frame
        assertEquals(0x18DAF110, f29.id)
        assertTrue(f29.isExtended)
        assertEquals("03 7F 22 31", f29.dataHex())
    }

    @Test
    fun `parses explicit DLC byte when ATD1 is active`() {
        val result = CanFrameParser.parseLine(
            rawLine = "7E8403410C1AF8",
            timestampUs = 5_000L,
            expectExtended = false,
            hasExplicitDlcByte = true
        )
        // 4 bytes: 03 41 0C 1A -> wait 5 bytes in string above? Let's test exact 4 bytes: 03410C1A
        assertTrue(result is CanLineParseResult.Ignored)

        val valid = CanFrameParser.parseLine(
            rawLine = "7E8403410C1A",
            timestampUs = 5_000L,
            expectExtended = false,
            hasExplicitDlcByte = true
        )
        val frame = (valid as CanLineParseResult.Frame).frame
        assertEquals(4, frame.dlc)
        assertEquals("03 41 0C 1A", frame.dataHex())
    }

    @Test
    fun `classifies BUFFER FULL, STOPPED, and CAN ERROR tokens`() {
        assertEquals(CanLineParseResult.Overflow, CanFrameParser.parseLine("BUFFER FULL", 1L))
        assertEquals(CanLineParseResult.Overflow, CanFrameParser.parseLine("STOPPED", 1L))
        assertTrue(CanFrameParser.parseLine("CAN ERROR", 1L) is CanLineParseResult.BusError)
        assertTrue(CanFrameParser.parseLine("<RX ERROR", 1L) is CanLineParseResult.BusError)
        assertEquals(CanLineParseResult.Ignored, CanFrameParser.parseLine("NO DATA", 1L))
    }
}
