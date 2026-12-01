package com.pavloglez.xcan.feature.logging.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.data.LoggingRepository
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.LogSession
import com.pavloglez.xcan.core.model.ObdConstants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LogSessionsState(
    val sessions: List<LogSession> = emptyList(),
    val isLoading: Boolean = true,
    val showDeleteAllConfirm: Boolean = false,
    val pendingDeleteSession: LogSession? = null
)

sealed interface LogSessionsIntent {
    data class DeleteSession(val session: LogSession) : LogSessionsIntent
    data object UndoDeleteSession : LogSessionsIntent
    data object DeleteAllSessions : LogSessionsIntent
    data object ConfirmDeleteAll : LogSessionsIntent
    data object DismissDeleteAll : LogSessionsIntent
}

@HiltViewModel
class LogSessionsViewModel @Inject constructor(
    private val loggingRepository: LoggingRepository,
    private val dispatcherProvider: DispatcherProvider
) : ViewModel() {

    constructor(loggingRepository: LoggingRepository) : this(
        loggingRepository = loggingRepository,
        dispatcherProvider = object : DispatcherProvider {
            override val main: CoroutineDispatcher = Dispatchers.Main
            override val io: CoroutineDispatcher = Dispatchers.IO
            override val default: CoroutineDispatcher = Dispatchers.Default
        }
    )

    private val _pendingDelete = MutableStateFlow<LogSession?>(null)
    private var deleteTimerJob: Job? = null

    val state: StateFlow<LogSessionsState> = combine(
        loggingRepository.getAllSessions(),
        _pendingDelete
    ) { sessions, pending ->
        LogSessionsState(
            sessions = sessions.filterNot { it.id == pending?.id },
            isLoading = false,
            pendingDeleteSession = pending
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(ObdConstants.STOP_TIMEOUT_MS),
        initialValue = LogSessionsState()
    )

    fun onIntent(intent: LogSessionsIntent) {
        when (intent) {
            is LogSessionsIntent.DeleteSession -> scheduleSoftDelete(intent.session)
            LogSessionsIntent.UndoDeleteSession -> {
                deleteTimerJob?.cancel()
                deleteTimerJob = null
                _pendingDelete.value = null
            }
            LogSessionsIntent.DeleteAllSessions -> Unit
            LogSessionsIntent.ConfirmDeleteAll -> {
                deleteTimerJob?.cancel()
                deleteTimerJob = null
                _pendingDelete.value = null
                viewModelScope.launch(dispatcherProvider.io) {
                    loggingRepository.deleteAllSessions()
                }
            }
            LogSessionsIntent.DismissDeleteAll -> Unit
        }
    }

    private fun scheduleSoftDelete(session: LogSession) {
        val previous = _pendingDelete.value
        deleteTimerJob?.cancel()
        if (previous != null && previous.id != session.id) {
            viewModelScope.launch(dispatcherProvider.io) {
                loggingRepository.deleteSession(previous)
            }
        }
        _pendingDelete.value = session
        deleteTimerJob = viewModelScope.launch(dispatcherProvider.default) {
            delay(UNDO_WINDOW_MS)
            val currentPending = _pendingDelete.value
            if (currentPending?.id == session.id) {
                _pendingDelete.value = null
                loggingRepository.deleteSession(currentPending)
            }
        }
    }

    companion object {
        internal const val UNDO_WINDOW_MS = 5_000L
    }
}
