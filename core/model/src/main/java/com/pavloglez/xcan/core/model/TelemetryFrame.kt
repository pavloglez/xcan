package com.pavloglez.xcan.core.model

data class TelemetryFrame(
    val id: String,
    val timestampMs: Long,
    val sensors: Map<String, Float>
)

data class LinkMetrics(
    val supplyVoltage: Float? = null,
    val latencyMs: Long? = null,
    val pollingHz: Float = 0f,
    val protocolName: String? = null
)
