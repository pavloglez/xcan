package com.pavloglez.xcan.core.can

import org.junit.Assert.assertEquals
import org.junit.Test

class CanShardPlannerTest {

    @Test
    fun `standard shards partition all 2048 11-bit CAN IDs with zero overlap or gaps`() {
        val shards = CanShardPlanner.planStandardShards()
        assertEquals(8, shards.size)

        for (canId in 0x000..0x7FF) {
            val matching = shards.filter { it.matches(canId) }
            assertEquals("ID 0x${canId.toString(16)} must match exactly 1 shard", 1, matching.size)
        }

        assertEquals("ATCF000", shards[0].elmFilterCommand())
        assertEquals("ATCM700", shards[0].elmMaskCommand())
        assertEquals("STFAP700,700", shards[7].stnPassFilterCommand())
    }

    @Test
    fun `extended shards format 8-char filter and mask commands`() {
        val shards = CanShardPlanner.planExtendedShards()
        assertEquals(8, shards.size)
        assertEquals("ATCF00000000", shards[0].elmFilterCommand())
        assertEquals("ATCM1C000000", shards[0].elmMaskCommand())
    }
}
