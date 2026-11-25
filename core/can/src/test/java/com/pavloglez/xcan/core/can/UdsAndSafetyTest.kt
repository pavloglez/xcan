package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.DtcType
import com.pavloglez.xcan.core.model.TxContext
import com.pavloglez.xcan.core.model.TxDecision
import com.pavloglez.xcan.core.model.TxDenialCode
import com.pavloglez.xcan.core.model.TxRequest
import com.pavloglez.xcan.core.model.UdsResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UdsAndSafetyTest {

    @Test
    fun `decodes positive DID response and VIN ASCII`() {
        val payload = listOf(0x62.toByte(), 0xF1.toByte(), 0x90.toByte()) +
            "WBA3A5C51DF358001".toByteArray(Charsets.US_ASCII).toList()

        val resp = UdsCodec.decodeResponse(payload, expectedRequestSid = UdsCodec.SID_READ_DATA_BY_ID)
        assertTrue(resp is UdsResponse.Positive)
        val didBytes = UdsCodec.extractDidValue((resp as UdsResponse.Positive).payload, UdsCodec.DID_VIN)
        assertEquals("WBA3A5C51DF358001", UdsCodec.decodeDidAsDisplayString(didBytes.orEmpty()))
    }

    @Test
    fun `decodes negative response including 0x78 ResponsePending`() {
        val pending = UdsCodec.decodeResponse(listOf(0x7F.toByte(), 0x22.toByte(), 0x78.toByte()))
        assertTrue(UdsCodec.isResponsePending(pending))

        val denied = UdsCodec.decodeResponse(listOf(0x7F.toByte(), 0x2E.toByte(), 0x33.toByte()))
        assertTrue(denied is UdsResponse.Negative)
        assertEquals("securityAccessDenied", (denied as UdsResponse.Negative).nrcName)
    }

    @Test
    fun `decodes UDS 0x19 02 DTC report`() {
        // 02 (subfn), FF (avail mask), [01 33 00 08] -> P0133 confirmed, [C1 00 87 04] -> U0100-87 pending
        val payload = listOf(0x02, 0xFF, 0x01, 0x33, 0x00, 0x08, 0xC1, 0x00, 0x87, 0x04).map { it.toByte() }
        val dtcs = UdsCodec.decodeUdsDtcReport(payload)
        assertEquals(2, dtcs.size)
        assertEquals("P0133", dtcs[0].code)
        assertEquals(DtcType.STORED, dtcs[0].type)
        assertEquals("U0100-87", dtcs[1].code)
        assertEquals(DtcType.PENDING, dtcs[1].type)
    }

    @Test
    fun `TxSafetyPolicy enforces arming, standstill, rate limit, and blocked services`() {
        val policy = TxSafetyPolicy()
        val safeUds = TxRequest.UdsCommand(0x7E0, 0x7E8, false, UdsCodec.SID_READ_DATA_BY_ID, listOf(0xF1.toByte(), 0x90.toByte()))
        val armedStopped = TxContext(isArmed = true, vehicleSpeedKph = 0f, framesInLastSecond = 0, nowMs = 1000L)

        assertEquals(TxDecision.Allowed, policy.evaluate(safeUds, armedStopped))

        val disarmed = policy.evaluate(safeUds, armedStopped.copy(isArmed = false))
        assertEquals(TxDenialCode.DISARMED, (disarmed as TxDecision.Denied).code)

        val moving = policy.evaluate(safeUds, armedStopped.copy(vehicleSpeedKph = 12f))
        assertEquals(TxDenialCode.VEHICLE_MOVING, (moving as TxDecision.Denied).code)

        val unknownSpeed = policy.evaluate(safeUds, armedStopped.copy(vehicleSpeedKph = null))
        assertEquals(TxDenialCode.SPEED_UNKNOWN, (unknownSpeed as TxDecision.Denied).code)

        val rateLimited = policy.evaluate(safeUds, armedStopped.copy(framesInLastSecond = 50))
        assertEquals(TxDenialCode.RATE_LIMITED, (rateLimited as TxDecision.Denied).code)

        // Blocked UDS flashing SID 0x34
        val flashReq = safeUds.copy(serviceId = UdsCodec.SID_REQUEST_DOWNLOAD)
        assertEquals(TxDenialCode.BLOCKED_SERVICE, (policy.evaluate(flashReq, armedStopped) as TxDecision.Denied).code)

        // Blocked UDS 0x28 smuggled inside raw ISO-TP frame on 0x7E0
        val smuggled = TxRequest.RawFrame(0x7E0, false, listOf(0x03, 0x28, 0x03, 0x01).map { it.toByte() })
        assertEquals(TxDenialCode.BLOCKED_SERVICE, (policy.evaluate(smuggled, armedStopped) as TxDecision.Denied).code)
    }

    @Test
    fun `CandumpFormatter and CsvFormatter produce compliant lines and aggregator tracks byte diffs`() {
        val f1 = CanFrame(1_732_560_000_123_456L, 0x7E8, false, listOf(0x06, 0x41, 0x00, 0xBE).map { it.toByte() })
        val f2 = CanFrame(1_732_560_000_223_456L, 0x7E8, false, listOf(0x06, 0x41, 0x05, 0xBE).map { it.toByte() })

        assertEquals("(1732560000.123456) can0 7E8#064100BE", CandumpFormatter.formatLine(f1))
        assertEquals("1732560000123456,7E8,false,4,06 41 00 BE", CsvFormatter.formatLine(f1))

        val agg = CanIdAggregator()
        agg.onFrame(f1)
        agg.onFrame(f2)
        val summary = agg.snapshot().single()
        assertEquals(2L, summary.count)
        assertEquals(1 shl 2, summary.changedByteMask) // only byte index 2 changed
        assertEquals(10f, summary.frequencyHz, 0.5f)
    }
}
