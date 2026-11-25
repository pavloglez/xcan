package com.pavloglez.xcan.core.data

import com.pavloglez.xcan.core.database.dao.LogEntryDao
import com.pavloglez.xcan.core.database.dao.LogSessionDao
import com.pavloglez.xcan.core.database.entity.LogEntryEntity
import com.pavloglez.xcan.core.database.entity.LogSessionEntity
import com.pavloglez.xcan.core.database.entity.toDomainModel
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.LogEntry
import com.pavloglez.xcan.core.model.LogSession
import com.pavloglez.xcan.core.model.ObdSensor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LoggingRepository @Inject constructor(
    private val dispatchers: DispatcherProvider,
    private val logSessionDao: LogSessionDao,
    private val logEntryDao: LogEntryDao
) {

    fun getAllSessions(): Flow<List<LogSession>> =
        logSessionDao.getAllSessions().map { entities ->
            entities.map { it.toDomainModel() }
        }

    fun getSessionById(id: String): Flow<LogSession?> =
        logSessionDao.getSessionById(id).map { it?.toDomainModel() }

    fun getEntriesForSession(sessionId: String): Flow<List<LogEntry>> =
        logEntryDao.getEntriesForSession(sessionId).map { entities ->
            entities.map { it.toDomainModel() }
        }

    suspend fun startSession(carId: String, carLabel: String): String {
        val id = UUID.randomUUID().toString()
        withContext(dispatchers.io) {
            logSessionDao.insertSession(
                LogSessionEntity(
                    id = id,
                    carId = carId,
                    carLabel = carLabel,
                    startTimeMs = System.currentTimeMillis()
                )
            )
        }
        return id
    }

    suspend fun pauseSession(sessionId: String) {
        withContext(dispatchers.io) {
            val session = logSessionDao.getActiveSession() ?: return@withContext
            logSessionDao.updateSession(session.copy(isPaused = true))
        }
    }

    suspend fun resumeSession(sessionId: String) {
        withContext(dispatchers.io) {
            val session = logSessionDao.getActiveSession() ?: return@withContext
            logSessionDao.updateSession(session.copy(isPaused = false))
        }
    }

    suspend fun stopSession(sessionId: String) {
        withContext(dispatchers.io) {
            val session = logSessionDao.getActiveSession() ?: return@withContext
            logSessionDao.updateSession(
                session.copy(endTimeMs = System.currentTimeMillis(), isPaused = false)
            )
        }
    }

    suspend fun record(sessionId: String, pid: String, value: Float) {
        withContext(dispatchers.io) {
            logEntryDao.insertEntry(
                LogEntryEntity(
                    sessionId = sessionId,
                    timestampMs = System.currentTimeMillis(),
                    pid = pid,
                    value = value
                )
            )
        }
    }

    suspend fun recordBatch(sessionId: String, readings: Map<String, Float>) {
        val now = System.currentTimeMillis()
        val entries = readings.map { (pid, value) ->
            LogEntryEntity(
                sessionId = sessionId,
                timestampMs = now,
                pid = pid,
                value = value
            )
        }
        withContext(dispatchers.io) {
            logEntryDao.insertEntries(entries)
        }
    }

    suspend fun exportSessionCsv(
        sessionId: String,
        sensorsByPid: Map<String, ObdSensor>,
        output: OutputStream
    ): Long = withContext(dispatchers.io) {
        val entries = getEntriesForSession(sessionId).first()
        val baseTimeMs = entries.firstOrNull()?.timestampMs ?: 0L
        var count = 0L
        BufferedWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { writer ->
            writer.write(CSV_HEADER)
            writer.newLine()
            for (entry in entries) {
                val sensor = sensorsByPid[entry.pid]
                val elapsedSec = (entry.timestampMs - baseTimeMs) / 1000.0
                val safeName = escapeCsv(sensor?.displayName ?: entry.pid)
                val safeUnit = escapeCsv(sensor?.unit ?: "")
                val line = String.format(
                    Locale.US,
                    "%d,%.3f,%s,%s,%.4f,%s",
                    entry.timestampMs,
                    elapsedSec,
                    entry.pid,
                    safeName,
                    entry.value,
                    safeUnit
                )
                writer.write(line)
                writer.newLine()
                count++
            }
            writer.flush()
        }
        count
    }

    private fun escapeCsv(raw: String): String {
        return if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }

    suspend fun deleteSession(session: LogSession) {
        withContext(dispatchers.io) {
            logSessionDao.deleteSession(
                LogSessionEntity(
                    id = session.id,
                    carId = session.carId,
                    carLabel = session.carLabel,
                    startTimeMs = session.startTimeMs,
                    endTimeMs = session.endTimeMs,
                    isPaused = session.isPaused
                )
            )
        }
    }

    suspend fun deleteAllSessions() {
        withContext(dispatchers.io) {
            logSessionDao.deleteAllSessions()
        }
    }

    suspend fun getEntryCount(sessionId: String): Int =
        withContext(dispatchers.io) {
            logEntryDao.getEntryCountForSession(sessionId)
        }

    companion object {
        const val CSV_HEADER = "timestamp_ms,elapsed_sec,pid,sensor_name,value,unit"
    }
}
