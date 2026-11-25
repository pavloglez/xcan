package com.pavloglez.xcan.feature.logging.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.data.LoggingRepository
import com.pavloglez.xcan.core.model.LogEntry
import com.pavloglez.xcan.core.model.LogSession
import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.SensorRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.OutputStream
import javax.inject.Inject

data class SensorMetricSeries(
    val pid: String,
    val displayName: String,
    val unit: String,
    val entries: List<LogEntry>
) {
    val minValue: Float get() = entries.minOfOrNull { it.value } ?: 0f
    val maxValue: Float get() = entries.maxOfOrNull { it.value } ?: 0f
    val avgValue: Float get() = if (entries.isEmpty()) 0f else entries.map { it.value }.average().toFloat()
}

data class LogSessionDetailState(
    val session: LogSession? = null,
    val series: List<SensorMetricSeries> = emptyList(),
    val isLoading: Boolean = true
) {
    val entriesByPid: Map<String, List<LogEntry>>
        get() = series.associate { it.pid to it.entries }

    val totalSamples: Int
        get() = series.sumOf { it.entries.size }

    val durationSec: Float
        get() {
            val allTs = series.flatMap { s -> s.entries.map { it.timestampMs } }
            val start = session?.startTimeMs ?: allTs.minOrNull() ?: return 0f
            val end = session?.endTimeMs ?: allTs.maxOrNull() ?: return 0f
            return ((end - start).coerceAtLeast(0L)) / 1000f
        }

    val effectiveHz: Float
        get() = if (durationSec > 0.05f) totalSamples / durationSec else 0f
}

sealed interface LogDetailEffect {
    data class LaunchCsvExport(val suggestedFileName: String) : LogDetailEffect
    data class ShowMessage(val message: String) : LogDetailEffect
}

@HiltViewModel
class LogSessionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val loggingRepository: LoggingRepository,
    private val sensorRepository: SensorRepository
) : ViewModel() {

    private val sessionId: String = checkNotNull(savedStateHandle["sessionId"])

    private val _effect = Channel<LogDetailEffect>(Channel.BUFFERED)
    val effect: Flow<LogDetailEffect> = _effect.receiveAsFlow()

    val state: StateFlow<LogSessionDetailState> = combine(
        loggingRepository.getSessionById(sessionId),
        loggingRepository.getEntriesForSession(sessionId),
        sensorRepository.getSensors()
    ) { session, entries, sensors ->
        val sensorMap = sensors.associateBy { it.pid }
        val metricSeries = entries.groupBy { it.pid }.map { (pid, logEntries) ->
            val sensor = sensorMap[pid] ?: sensorRepository.getSensorByPidSync(pid)
            SensorMetricSeries(
                pid = pid,
                displayName = sensor.displayName,
                unit = sensor.unit,
                entries = logEntries
            )
        }
        LogSessionDetailState(
            session = session,
            series = metricSeries,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(ObdConstants.STOP_TIMEOUT_MS),
        initialValue = LogSessionDetailState()
    )

    fun requestCsvExport() {
        val label = state.value.session?.carLabel?.replace(" ", "_")?.lowercase() ?: "telemetry"
        _effect.trySend(LogDetailEffect.LaunchCsvExport("xcan_${label}_${sessionId.take(6)}.csv"))
    }

    fun exportCsvToStream(output: OutputStream) {
        viewModelScope.launch {
            runCatching {
                val sensorsByPid = sensorRepository.getSensors().first().associateBy { it.pid }
                loggingRepository.exportSessionCsv(sessionId, sensorsByPid, output)
            }.onSuccess { rows ->
                _effect.trySend(LogDetailEffect.ShowMessage("EXPORTED $rows SAMPLES TO CSV"))
            }.onFailure { err ->
                _effect.trySend(LogDetailEffect.ShowMessage("CSV EXPORT FAILED: ${err.message}"))
            }
        }
    }
}
