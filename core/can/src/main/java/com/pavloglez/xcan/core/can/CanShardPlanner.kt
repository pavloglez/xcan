package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.CanFilter

data class CanShard(
    val index: Int,
    val total: Int,
    val filter: CanFilter,
    val label: String
) {
    fun elmFilterCommand(): String = "ATCF${formatHex(filter.filterId, filter.isExtended)}"
    fun elmMaskCommand(): String = "ATCM${formatHex(filter.mask, filter.isExtended)}"
    fun stnPassFilterCommand(): String =
        "STFAP${formatHex(filter.filterId, filter.isExtended)},${formatHex(filter.mask, filter.isExtended)}"

    fun matches(canId: Int): Boolean = (canId and filter.mask) == (filter.filterId and filter.mask)

    private fun formatHex(value: Int, extended: Boolean): String = if (extended) {
        value.toUInt().toString(16).uppercase().padStart(8, '0')
    } else {
        value.toUInt().toString(16).uppercase().padStart(3, '0')
    }
}

/**
 * Generates non-overlapping hardware CAN acceptance filter masks to sweep the entire bus
 * in time-sliced windows on low-bandwidth ELM327 BLE clones without overflowing the UART buffer.
 */
object CanShardPlanner {

    private const val STANDARD_SLICE_COUNT = 8
    private const val STANDARD_MASK = 0x700
    private const val STANDARD_STEP = 0x100

    private const val EXTENDED_SLICE_COUNT = 8
    private const val EXTENDED_MASK = 0x1C000000
    private const val EXTENDED_STEP = 0x04000000

    fun planStandardShards(): List<CanShard> = List(STANDARD_SLICE_COUNT) { idx ->
        val start = idx * STANDARD_STEP
        val end = start + STANDARD_STEP - 1
        val startHex = start.toString(16).uppercase().padStart(3, '0')
        val endHex = end.toString(16).uppercase().padStart(3, '0')
        CanShard(
            index = idx,
            total = STANDARD_SLICE_COUNT,
            filter = CanFilter(filterId = start, mask = STANDARD_MASK, isExtended = false),
            label = "0x$startHex..0x$endHex"
        )
    }

    fun planExtendedShards(): List<CanShard> = List(EXTENDED_SLICE_COUNT) { idx ->
        val start = idx * EXTENDED_STEP
        val end = start + EXTENDED_STEP - 1
        val startHex = start.toUInt().toString(16).uppercase().padStart(8, '0')
        val endHex = end.toUInt().toString(16).uppercase().padStart(8, '0')
        CanShard(
            index = idx,
            total = EXTENDED_SLICE_COUNT,
            filter = CanFilter(filterId = start, mask = EXTENDED_MASK, isExtended = true),
            label = "0x$startHex..0x$endHex"
        )
    }

    fun plan(isExtended: Boolean): List<CanShard> =
        if (isExtended) planExtendedShards() else planStandardShards()
}
