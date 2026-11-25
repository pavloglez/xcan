package com.pavloglez.xcan.core.model

enum class GatewayStatus {
    UNKNOWN,
    OPEN_BUS,
    FILTERED_GATEWAY
}

data class DiscoveryOptions(
    val busProfile: CanBusProfile = CanBusProfile.HS_CAN_11_500,
    val deepPhysicalSweep: Boolean = false,
    val queryIdentityDids: Boolean = true,
    val queryUdsDtcs: Boolean = true,
    val physicalRangeStart: Int = 0x700,
    val physicalRangeEnd: Int = 0x7F7
)

sealed interface DiscoveryEvent {
    data class Progress(val checked: Int, val total: Int, val currentIdHex: String) : DiscoveryEvent
    data class Found(val ecu: EcuNode) : DiscoveryEvent
    data class Done(val ecus: List<EcuNode>, val busProfile: CanBusProfile) : DiscoveryEvent
    data class Failed(val reason: String) : DiscoveryEvent
}

enum class MonitorMode {
    RAW_SNIFF,
    SHARDED_SWEEP,
    GATEWAY_UDS_POLL
}

data class CanFilter(
    val filterId: Int,
    val mask: Int,
    val isExtended: Boolean = false
)

data class MonitorConfig(
    val busProfile: CanBusProfile = CanBusProfile.HS_CAN_11_500,
    val mode: MonitorMode = MonitorMode.RAW_SNIFF,
    val hardwareFilter: CanFilter? = null,
    val autoRestartOnOverflow: Boolean = true,
    val shardWindowMs: Long = 2_000L,
    val udsTargetEcu: EcuNode? = null,
    val udsDidsToPoll: List<Int> = listOf(0xF190, 0xF187, 0xF195)
)

sealed interface MonitorWarning {
    data class BufferOverflow(val totalOverflows: Int) : MonitorWarning
    data class BusError(val token: String) : MonitorWarning
    data object FilteredGatewayDetected : MonitorWarning
}

data class MonitorStats(
    val framesPerSecond: Float = 0f,
    val totalFrames: Long = 0L,
    val droppedFrames: Long = 0L,
    val overflowCount: Int = 0,
    val activeShardIndex: Int = 0,
    val totalShards: Int = 1,
    val activeFilterLabel: String = "ALL",
    val busLoadPercent: Float = 0f,
    val peakBusLoadPercent: Float = 0f
)

data class CanIdSummary(
    val id: Int,
    val isExtended: Boolean,
    val lastData: List<Byte>,
    val changedByteMask: Int,
    val count: Long,
    val frequencyHz: Float,
    val lastTimestampUs: Long,
    val label: String? = null
) {
    fun idHex(): String = EcuNode.formatCanId(id, isExtended)
    fun dataHex(): String = lastData.joinToString(" ") { byte ->
        (byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
    }
    fun cycleTimeMs(): Int? = if (frequencyHz > 0.05f) (1000f / frequencyHz).toInt().coerceAtLeast(1) else null
}

sealed interface UdsResponse {
    data class Positive(val serviceId: Int, val payload: List<Byte>) : UdsResponse
    data class Negative(
        val requestedServiceId: Int,
        val nrc: Int,
        val nrcName: String
    ) : UdsResponse
    data class Error(val message: String) : UdsResponse
}

data class UdsDidReading(
    val ecuResponseId: Int,
    val did: Int,
    val rawBytes: List<Byte>,
    val decodedText: String,
    val timestampMs: Long
) {
    fun didHex(): String = did.toUInt().toString(16).uppercase().padStart(4, '0')
}

sealed interface TxRequest {
    val targetId: Int
    val isExtended: Boolean

    data class RawFrame(
        override val targetId: Int,
        override val isExtended: Boolean,
        val payload: List<Byte>
    ) : TxRequest

    data class UdsCommand(
        override val targetId: Int,
        val expectedResponseId: Int,
        override val isExtended: Boolean,
        val serviceId: Int,
        val payload: List<Byte>
    ) : TxRequest
}

data class TxContext(
    val isArmed: Boolean,
    val vehicleSpeedKph: Float?,
    val framesInLastSecond: Int,
    val nowMs: Long
)

sealed interface TxDecision {
    data object Allowed : TxDecision
    data class Denied(val reason: String, val code: TxDenialCode) : TxDecision
}

enum class TxDenialCode {
    DISARMED,
    BLOCKED_SERVICE,
    VEHICLE_MOVING,
    SPEED_UNKNOWN,
    RATE_LIMITED,
    INVALID_PAYLOAD
}

data class TxResult(
    val decision: TxDecision,
    val rawResponseLines: List<String> = emptyList(),
    val udsResponse: UdsResponse? = null,
    val timestampMs: Long = 0L
)

data class CanSessionSummary(
    val id: String,
    val name: String,
    val busProfile: CanBusProfile,
    val startedAtMs: Long,
    val endedAtMs: Long?,
    val frameCount: Long,
    val uniqueIdCount: Int,
    val gatewayStatus: GatewayStatus
)

data class TxAuditRecord(
    val id: Long = 0L,
    val timestampMs: Long,
    val targetId: Int,
    val isExtended: Boolean,
    val serviceId: Int?,
    val payloadHex: String,
    val allowed: Boolean,
    val denialReason: String?,
    val responseSummary: String?
)
