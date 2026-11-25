package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.CanIdSummary

/**
 * Aggregates live CAN frames per arbitration ID for throttled UI rendering (e.g. 10 Hz)
 * with changed-byte bitmask highlighting and per-ID frequency estimation.
 */
class CanIdAggregator {

    private data class MutableEntry(
        val id: Int,
        val isExtended: Boolean,
        var lastData: List<Byte>,
        var changedByteMask: Int,
        var count: Long,
        var lastTimestampUs: Long,
        var emaIntervalUs: Double
    )

    private val entries = LinkedHashMap<Int, MutableEntry>()

    @Synchronized
    fun onFrame(frame: CanFrame) {
        val existing = entries[frame.id]
        if (existing == null) {
            entries[frame.id] = MutableEntry(
                id = frame.id,
                isExtended = frame.isExtended,
                lastData = frame.data,
                changedByteMask = 0,
                count = 1L,
                lastTimestampUs = frame.timestampUs,
                emaIntervalUs = 0.0
            )
            return
        }

        var diffMask = 0
        val maxLen = maxOf(existing.lastData.size, frame.data.size)
        for (i in 0 until maxLen) {
            val prev = existing.lastData.getOrNull(i)
            val curr = frame.data.getOrNull(i)
            if (prev != curr) {
                diffMask = diffMask or (1 shl i)
            }
        }

        val deltaUs = (frame.timestampUs - existing.lastTimestampUs).coerceAtLeast(1L)
        existing.emaIntervalUs = if (existing.emaIntervalUs <= 0.0) {
            deltaUs.toDouble()
        } else {
            (existing.emaIntervalUs * 0.7) + (deltaUs * 0.3)
        }
        existing.lastData = frame.data
        existing.changedByteMask = diffMask
        existing.count += 1L
        existing.lastTimestampUs = frame.timestampUs
    }

    @Synchronized
    fun snapshot(): List<CanIdSummary> {
        return entries.values
            .sortedBy { it.id }
            .map { e ->
                val hz = if (e.emaIntervalUs > 0.0) {
                    (1_000_000.0 / e.emaIntervalUs).toFloat()
                } else {
                    0f
                }
                CanIdSummary(
                    id = e.id,
                    isExtended = e.isExtended,
                    lastData = e.lastData,
                    changedByteMask = e.changedByteMask,
                    count = e.count,
                    frequencyHz = hz,
                    lastTimestampUs = e.lastTimestampUs
                )
            }
    }

    @Synchronized
    fun uniqueIdCount(): Int = entries.size

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
