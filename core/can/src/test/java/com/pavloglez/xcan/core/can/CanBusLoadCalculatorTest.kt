package com.pavloglez.xcan.core.can

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanBusLoadCalculatorTest {

    @Test
    fun `zero frames yields zero bus load`() {
        assertEquals(0f, CanBusLoadCalculator.estimateBusLoadPercent(0f, 500))
    }

    @Test
    fun `2000 fps on 500kbps standard CAN is roughly 50 percent load`() {
        val load = CanBusLoadCalculator.estimateBusLoadPercent(
            framesPerSecond = 2000f,
            baudRateKbps = 500,
            isExtended = false,
            avgPayloadBytes = 8
        )
        assertTrue("Expected load between 45% and 56%, got $load", load in 45f..56f)
    }
}
