package com.pavloglez.xcan.core.model

enum class MonitorState {
    READY,
    INCOMPLETE,
    NOT_SUPPORTED
}

data class ReadinessMonitor(
    val id: String,
    val label: String,
    val state: MonitorState
)

data class ImReadinessStatus(
    val milOn: Boolean,
    val ecuDtcCount: Int,
    val isCompressionIgnition: Boolean,
    val monitors: List<ReadinessMonitor>
) {
    val supportedMonitors: List<ReadinessMonitor>
        get() = monitors.filter { it.state != MonitorState.NOT_SUPPORTED }

    val readyCount: Int
        get() = supportedMonitors.count { it.state == MonitorState.READY }

    val supportedCount: Int
        get() = supportedMonitors.size
}

data class FreezeFrameSnapshot(
    val frameNumber: Int = 0,
    val triggerDtc: String? = null,
    val rpm: Float? = null,
    val speedKmh: Float? = null,
    val shortTermFuelTrimPercent: Float? = null,
    val coolantCelsius: Float? = null,
    val engineLoadPercent: Float? = null,
    val mafGramsPerSec: Float? = null
) {
    val hasAnyTelemetry: Boolean
        get() = rpm != null || speedKmh != null || shortTermFuelTrimPercent != null ||
            coolantCelsius != null || engineLoadPercent != null || mafGramsPerSec != null
}

enum class EcuScanUnitState {
    QUEUED,
    SCANNING,
    VERIFIED_CLEAN,
    FAULT_FLAGGED,
    UNREACHABLE
}

data class EcuScanUnit(
    val indexLabel: String,
    val name: String,
    val subtitle: String,
    val canIdHex: String,
    val state: EcuScanUnitState,
    val faultCount: Int = 0,
    val progressPercent: Int = 0
)

data class DtcScanProgress(
    val overallPercent: Int = 0,
    val stageLabel: String = "INITIALIZING",
    val pidsQueried: Int = 0,
    val elapsedMs: Long = 0L,
    val faultsFoundSoFar: Int = 0,
    val isHeld: Boolean = false,
    val ecuUnits: List<EcuScanUnit> = emptyList()
)
