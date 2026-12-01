package com.pavloglez.xcan.feature.dashboard.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.data.LoggingRepository
import com.pavloglez.xcan.core.data.LoggingService
import com.pavloglez.xcan.core.data.LoggingState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.pavloglez.xcan.core.model.ObdConstants

data class LoggingViewState(
    val loggingState: LoggingState = LoggingState.Idle
)

@HiltViewModel
class LoggingViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val loggingRepository: LoggingRepository,
    private val bleDataSource: BleDataSource?
) : ViewModel() {

    constructor(
        context: Context,
        loggingRepository: LoggingRepository
    ) : this(
        context = context,
        loggingRepository = loggingRepository,
        bleDataSource = null
    )

    val state: StateFlow<LoggingViewState> = LoggingService.loggingState.map {
        LoggingViewState(it)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(ObdConstants.STOP_TIMEOUT_MS), LoggingViewState())

    fun startLogging(carId: String, carLabel: String) {
        if (runCatching { bleDataSource?.isVirtualSession?.value ?: false }.getOrDefault(false)) return
        viewModelScope.launch {
            val sessionId = loggingRepository.startSession(carId, carLabel)
            val startMs = System.currentTimeMillis()
            androidx.core.content.ContextCompat.startForegroundService(
                context,
                LoggingService.startIntent(context, sessionId, carLabel, startMs)
            )
        }
    }

    fun pauseLogging() {
        val current = state.value.loggingState as? LoggingState.Recording ?: return
        context.startService(LoggingService.pauseIntent(context, current.sessionId))
    }

    fun resumeLogging() {
        val current = state.value.loggingState as? LoggingState.Paused ?: return
        context.startService(LoggingService.resumeIntent(context, current.sessionId))
    }

    fun stopLogging() {
        val current = state.value.loggingState
        val sessionId = when (current) {
            is LoggingState.Recording -> current.sessionId
            is LoggingState.Paused -> current.sessionId
            else -> return
        }
        context.startService(LoggingService.stopIntent(context, sessionId))
    }
}
