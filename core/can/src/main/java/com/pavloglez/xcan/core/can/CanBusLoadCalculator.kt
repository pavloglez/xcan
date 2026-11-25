package com.pavloglez.xcan.core.can

/**
 * Computes deterministic CAN bus load utilization percentage from observed frame rate,
 * bus baud rate, identifier width (11-bit vs 29-bit), and payload length including bit-stuffing overhead.
 */
object CanBusLoadCalculator {
    // ISO 11898-1: 11-bit base frame overhead ~47 bits, 29-bit extended frame overhead ~67 bits + ~1.15 bit-stuffing factor
    private const val STANDARD_OVERHEAD_BITS = 47f
    private const val EXTENDED_OVERHEAD_BITS = 67f
    private const val BIT_STUFFING_FACTOR = 1.15f

    fun estimateBusLoadPercent(
        framesPerSecond: Float,
        baudRateKbps: Int,
        isExtended: Boolean = false,
        avgPayloadBytes: Int = 8
    ): Float {
        if (framesPerSecond <= 0f || baudRateKbps <= 0) return 0f
        val clampedBytes = avgPayloadBytes.coerceIn(0, 8)
        val baseBits = if (isExtended) EXTENDED_OVERHEAD_BITS else STANDARD_OVERHEAD_BITS
        val avgBitsPerFrame = (baseBits + (clampedBytes * 8f)) * BIT_STUFFING_FACTOR
        val bitsPerSecond = framesPerSecond * avgBitsPerFrame
        val capacityBitsPerSecond = baudRateKbps * 1_000f
        return ((bitsPerSecond / capacityBitsPerSecond) * 100f).coerceIn(0f, 100f)
    }
}
