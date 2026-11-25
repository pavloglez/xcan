package com.pavloglez.xcan.core.can

import com.pavloglez.xcan.core.model.CanFrame

data class IsoTpMessage(
    val sourceId: Int,
    val isExtended: Boolean,
    val payload: List<Byte>,
    val timestampUs: Long
)

/**
 * ISO 15765-2 (ISO-TP) transport-layer reassembler for CAN frames.
 * Tracks concurrent multi-frame sessions per source CAN ID with N_Cr timeout eviction.
 */
class IsoTpReassembler(
    private val consecutiveFrameTimeoutUs: Long = DEFAULT_NCR_TIMEOUT_US
) {
    private data class InProgressSession(
        val sourceId: Int,
        val isExtended: Boolean,
        val expectedLength: Int,
        var nextSequenceNumber: Int,
        var lastTimestampUs: Long,
        val buffer: MutableList<Byte>
    )

    private val sessions = mutableMapOf<Int, InProgressSession>()

    fun onFrame(frame: CanFrame): IsoTpMessage? {
        evictExpired(frame.timestampUs)
        if (frame.data.isEmpty()) return null

        val pciByte = frame.data[0].toInt() and 0xFF
        val frameType = (pciByte ushr 4) and 0x0F

        return when (frameType) {
            FRAME_TYPE_SINGLE -> handleSingleFrame(frame, pciByte)
            FRAME_TYPE_FIRST -> handleFirstFrame(frame, pciByte)
            FRAME_TYPE_CONSECUTIVE -> handleConsecutiveFrame(frame, pciByte)
            FRAME_TYPE_FLOW_CONTROL -> null // FC frames are control signals, not payload
            else -> null
        }
    }

    fun reset() {
        sessions.clear()
    }

    fun activeSessionCount(): Int = sessions.size

    private fun handleSingleFrame(frame: CanFrame, pciByte: Int): IsoTpMessage? {
        val length = pciByte and 0x0F
        if (length <= 0 || length > 7 || frame.data.size < 1 + length) return null
        sessions.remove(frame.id)
        return IsoTpMessage(
            sourceId = frame.id,
            isExtended = frame.isExtended,
            payload = frame.data.subList(1, 1 + length).toList(),
            timestampUs = frame.timestampUs
        )
    }

    private fun handleFirstFrame(frame: CanFrame, pciByte: Int): IsoTpMessage? {
        if (frame.data.size < 2) return null
        val secondByte = frame.data[1].toInt() and 0xFF
        val totalLength = ((pciByte and 0x0F) shl 8) or secondByte
        if (totalLength <= 6 || totalLength > MAX_ISOTP_LENGTH) return null

        val initialData = frame.data.drop(2)
        val buffer = ArrayList<Byte>(totalLength)
        buffer.addAll(initialData.take(totalLength))

        sessions[frame.id] = InProgressSession(
            sourceId = frame.id,
            isExtended = frame.isExtended,
            expectedLength = totalLength,
            nextSequenceNumber = 1,
            lastTimestampUs = frame.timestampUs,
            buffer = buffer
        )
        return null
    }

    private fun handleConsecutiveFrame(frame: CanFrame, pciByte: Int): IsoTpMessage? {
        val session = sessions[frame.id] ?: return null
        val seqNum = pciByte and 0x0F
        if (seqNum != session.nextSequenceNumber) {
            // Sequence error aborts current ISO-TP reception per ISO 15765-2
            sessions.remove(frame.id)
            return null
        }

        val remaining = session.expectedLength - session.buffer.size
        val chunk = frame.data.drop(1).take(remaining)
        session.buffer.addAll(chunk)
        session.nextSequenceNumber = (session.nextSequenceNumber + 1) and 0x0F
        session.lastTimestampUs = frame.timestampUs

        return if (session.buffer.size >= session.expectedLength) {
            sessions.remove(frame.id)
            IsoTpMessage(
                sourceId = session.sourceId,
                isExtended = session.isExtended,
                payload = session.buffer.toList(),
                timestampUs = frame.timestampUs
            )
        } else {
            null
        }
    }

    private fun evictExpired(nowUs: Long) {
        val iterator = sessions.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowUs - entry.value.lastTimestampUs > consecutiveFrameTimeoutUs) {
                iterator.remove()
            }
        }
    }

    companion object {
        const val DEFAULT_NCR_TIMEOUT_US = 1_000_000L
        const val MAX_ISOTP_LENGTH = 4095
        private const val FRAME_TYPE_SINGLE = 0x0
        private const val FRAME_TYPE_FIRST = 0x1
        private const val FRAME_TYPE_CONSECUTIVE = 0x2
        private const val FRAME_TYPE_FLOW_CONTROL = 0x3
    }
}
