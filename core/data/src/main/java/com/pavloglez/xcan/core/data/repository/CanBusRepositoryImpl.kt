package com.pavloglez.xcan.core.data.repository

import com.pavloglez.xcan.core.bluetooth.CanBusDataSource
import com.pavloglez.xcan.core.can.CandumpFormatter
import com.pavloglez.xcan.core.can.CsvFormatter
import com.pavloglez.xcan.core.data.CanBusRepository
import com.pavloglez.xcan.core.data.CanExportFormat
import com.pavloglez.xcan.core.database.dao.CanBusDao
import com.pavloglez.xcan.core.database.entity.CanFrameEntity
import com.pavloglez.xcan.core.database.entity.CanSessionEntity
import com.pavloglez.xcan.core.database.entity.EcuNodeEntity
import com.pavloglez.xcan.core.database.entity.TxAuditEntity
import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.CanSessionSummary
import com.pavloglez.xcan.core.model.DiscoveryEvent
import com.pavloglez.xcan.core.model.DiscoveryOptions
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.MonitorConfig
import com.pavloglez.xcan.core.model.MonitorStats
import com.pavloglez.xcan.core.model.MonitorWarning
import com.pavloglez.xcan.core.model.TxAuditRecord
import com.pavloglez.xcan.core.model.TxRequest
import com.pavloglez.xcan.core.model.TxResult
import com.pavloglez.xcan.core.model.UdsDidReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CanBusRepositoryImpl @Inject constructor(
    private val canBusDataSource: CanBusDataSource,
    private val canBusDao: CanBusDao,
    private val dispatcherProvider: DispatcherProvider
) : CanBusRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val batchMutex = Mutex()
    private val pendingBatch = mutableListOf<CanFrameEntity>()
    private val recordedUniqueIds = mutableSetOf<Int>()

    private var recordingJob: Job? = null
    private var flushJob: Job? = null
    private var activeSessionId: String? = null
    private var recordedFrameCount: Long = 0L

    private val _isRecording = MutableStateFlow(false)
    override val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    override val adapterCapabilities: StateFlow<AdapterCapabilities?> = canBusDataSource.adapterCapabilities
    override val isVirtualSession: StateFlow<Boolean> = canBusDataSource.isVirtualSession
    override val liveFrames: Flow<CanFrame> = canBusDataSource.frames
    override val liveDidReadings: Flow<UdsDidReading> = canBusDataSource.didReadings
    override val monitorWarnings: Flow<MonitorWarning> = canBusDataSource.warnings
    override val monitorStats: StateFlow<MonitorStats> = canBusDataSource.monitorStats
    override val gatewayStatus: StateFlow<GatewayStatus> = canBusDataSource.gatewayStatus
    override val isMonitoring: StateFlow<Boolean> = canBusDataSource.isMonitoring
    override val isArmed: StateFlow<Boolean> = canBusDataSource.isArmed
    override val lastVerifiedSpeedKph: StateFlow<Float?> = canBusDataSource.lastVerifiedSpeedKph

    init {
        // Persist every TX audit event automatically into SQLCipher storage (skipped in virtual demo mode)
        scope.launch {
            canBusDataSource.txAuditEvents.collect { record ->
                if (!isVirtualModeActive()) {
                    canBusDao.insertTxAudit(record.toEntity())
                }
            }
        }
    }

    private fun isVirtualModeActive(): Boolean =
        runCatching { canBusDataSource.isVirtualSession.value }.getOrDefault(false)

    override fun observeSavedEcus(): Flow<List<EcuNode>> {
        return canBusDao.observeEcuNodes().map { list -> list.map { it.toDomain() } }
    }

    override fun observeSessions(): Flow<List<CanSessionSummary>> {
        return canBusDao.observeSessions().map { list -> list.map { it.toDomain() } }
    }

    override fun observeTxAuditLogs(): Flow<List<TxAuditRecord>> {
        return canBusDao.observeRecentTxAudits().map { list -> list.map { it.toDomain() } }
    }

    override fun discoverEcus(options: DiscoveryOptions): Flow<DiscoveryEvent> {
        return canBusDataSource.discoverEcus(options).onEach { event ->
            if (event is DiscoveryEvent.Done && event.ecus.isNotEmpty() && !isVirtualModeActive()) {
                val now = System.currentTimeMillis()
                withContext(dispatcherProvider.io) {
                    canBusDao.upsertEcuNodes(event.ecus.map { it.toEntity(now) })
                }
            }
        }
    }

    override fun startMonitor(config: MonitorConfig) {
        canBusDataSource.startMonitor(config)
    }

    override fun stopMonitor() {
        canBusDataSource.stopMonitor()
    }

    override suspend fun startRecording(sessionName: String, busProfile: CanBusProfile): String {
        if (isVirtualModeActive()) {
            throw IllegalStateException("CAN capture recording is disabled in Virtual Demo mode.")
        }
        stopRecording()
        val sessionId = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()

        withContext(dispatcherProvider.io) {
            canBusDao.insertSession(
                CanSessionEntity(
                    id = sessionId,
                    name = sessionName.ifBlank { "CAN Capture ${busProfile.shortName}" },
                    busProfile = busProfile.name,
                    startedAtMs = startedAt,
                    endedAtMs = null,
                    frameCount = 0L,
                    uniqueIdCount = 0,
                    gatewayStatus = canBusDataSource.gatewayStatus.value.name
                )
            )
        }

        batchMutex.withLock {
            pendingBatch.clear()
            recordedUniqueIds.clear()
            recordedFrameCount = 0L
            activeSessionId = sessionId
        }
        _isRecording.value = true

        recordingJob = scope.launch {
            try {
                canBusDataSource.frames.collect { frame ->
                    val shouldFlush = batchMutex.withLock {
                        pendingBatch.add(
                            CanFrameEntity(
                                sessionId = sessionId,
                                timestampUs = frame.timestampUs,
                                canId = frame.id,
                                isExtended = frame.isExtended,
                                data = frame.data.toByteArray()
                            )
                        )
                        recordedUniqueIds.add(frame.id)
                        recordedFrameCount++
                        pendingBatch.size >= BATCH_SIZE_THRESHOLD
                    }
                    if (shouldFlush) {
                        flushPendingBatch(sessionId, endedAtMs = null)
                    }
                }
            } catch (_: CancellationException) {
                // Expected when stopRecording() cancels collector
            }
        }

        flushJob = scope.launch {
            while (isActive) {
                delay(FLUSH_INTERVAL_MS)
                flushPendingBatch(sessionId, endedAtMs = null)
            }
        }

        return sessionId
    }

    override suspend fun stopRecording() {
        val sessionId = activeSessionId ?: return
        recordingJob?.cancel()
        recordingJob = null
        flushJob?.cancel()
        flushJob = null

        withContext(NonCancellable + dispatcherProvider.io) {
            flushPendingBatch(sessionId, endedAtMs = System.currentTimeMillis())
            batchMutex.withLock {
                activeSessionId = null
            }
            _isRecording.value = false
        }
    }

    override suspend fun deleteSession(sessionId: String) {
        withContext(dispatcherProvider.io) {
            canBusDao.deleteSession(sessionId)
        }
    }

    override suspend fun exportSession(
        sessionId: String,
        format: CanExportFormat,
        output: OutputStream
    ): Long = withContext(dispatcherProvider.io) {
        var exportedCount = 0L
        var offset = 0
        BufferedWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { writer ->
            if (format == CanExportFormat.CSV) {
                writer.write(CsvFormatter.HEADER)
                writer.newLine()
            }
            while (true) {
                val page = canBusDao.getFramesPage(sessionId, EXPORT_PAGE_SIZE, offset)
                if (page.isEmpty()) break
                for (entity in page) {
                    val frame = CanFrame(
                        timestampUs = entity.timestampUs,
                        id = entity.canId,
                        isExtended = entity.isExtended,
                        data = entity.data.toList()
                    )
                    val line = when (format) {
                        CanExportFormat.CANDUMP -> CandumpFormatter.formatLine(frame)
                        CanExportFormat.CSV -> CsvFormatter.formatLine(frame)
                    }
                    writer.write(line)
                    writer.newLine()
                    exportedCount++
                }
                offset += page.size
            }
            writer.flush()
        }
        exportedCount
    }

    override fun armTransmitter(confirmationText: String): Boolean =
        canBusDataSource.armTransmitter(confirmationText)

    override fun disarmTransmitter() {
        canBusDataSource.disarmTransmitter()
    }

    override suspend fun refreshVehicleSpeedKph(): Float? =
        canBusDataSource.refreshVehicleSpeedKph()

    override suspend fun transmit(request: TxRequest): TxResult =
        canBusDataSource.transmit(request)

    private suspend fun flushPendingBatch(sessionId: String, endedAtMs: Long?) {
        val toInsert: List<CanFrameEntity>
        val count: Long
        val uniqueIds: Int
        batchMutex.withLock {
            toInsert = pendingBatch.toList()
            pendingBatch.clear()
            count = recordedFrameCount
            uniqueIds = recordedUniqueIds.size
        }
        if (toInsert.isNotEmpty()) {
            canBusDao.insertFrames(toInsert)
        }
        canBusDao.updateSessionSummary(
            sessionId = sessionId,
            endedAtMs = endedAtMs,
            frameCount = count,
            uniqueIdCount = uniqueIds,
            gatewayStatus = canBusDataSource.gatewayStatus.value.name
        )
    }

    private fun EcuNode.toEntity(timestampMs: Long) = EcuNodeEntity(
        busProfile = busProfile.name,
        requestId = requestId,
        responseId = responseId,
        isExtended = isExtended,
        name = name,
        vin = vin,
        partNumber = partNumber,
        softwareVersion = softwareVersion,
        dtcCount = dtcCount,
        lastSeenAtMs = timestampMs
    )

    private fun EcuNodeEntity.toDomain() = EcuNode(
        requestId = requestId,
        responseId = responseId,
        isExtended = isExtended,
        busProfile = runCatching { CanBusProfile.valueOf(busProfile) }.getOrDefault(CanBusProfile.HS_CAN_11_500),
        name = name,
        vin = vin,
        partNumber = partNumber,
        softwareVersion = softwareVersion,
        dtcCount = dtcCount
    )

    private fun CanSessionEntity.toDomain() = CanSessionSummary(
        id = id,
        name = name,
        busProfile = runCatching { CanBusProfile.valueOf(busProfile) }.getOrDefault(CanBusProfile.HS_CAN_11_500),
        startedAtMs = startedAtMs,
        endedAtMs = endedAtMs,
        frameCount = frameCount,
        uniqueIdCount = uniqueIdCount,
        gatewayStatus = runCatching { GatewayStatus.valueOf(gatewayStatus) }.getOrDefault(GatewayStatus.UNKNOWN)
    )

    private fun TxAuditRecord.toEntity() = TxAuditEntity(
        timestampMs = timestampMs,
        targetId = targetId,
        isExtended = isExtended,
        serviceId = serviceId,
        payloadHex = payloadHex,
        allowed = allowed,
        denialReason = denialReason,
        responseSummary = responseSummary
    )

    private fun TxAuditEntity.toDomain() = TxAuditRecord(
        id = id,
        timestampMs = timestampMs,
        targetId = targetId,
        isExtended = isExtended,
        serviceId = serviceId,
        payloadHex = payloadHex,
        allowed = allowed,
        denialReason = denialReason,
        responseSummary = responseSummary
    )

    companion object {
        private const val BATCH_SIZE_THRESHOLD = 500
        private const val FLUSH_INTERVAL_MS = 500L
        private const val EXPORT_PAGE_SIZE = 1_000
    }
}
