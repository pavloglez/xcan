package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.AdapterCapabilities
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface TransportState {
    data object Disconnected : TransportState
    data object Initializing : TransportState
    data object Ready : TransportState
    data object Monitoring : TransportState
    data class Error(val message: String) : TransportState
}

sealed interface ElmResponse {
    data class Lines(val lines: List<String>) : ElmResponse
    data object NoData : ElmResponse
    data class Error(val token: String) : ElmResponse
    data object Timeout : ElmResponse
}

/**
 * Single serialized owner of ELM327 / STN adapter I/O.
 * Guarantees prompt-delimited framing, BLE MTU chunk reassembly,
 * mutex-serialized request/response, and clean monitor mode streaming.
 */
interface ElmTransport {
    val state: StateFlow<TransportState>
    val adapterCapabilities: StateFlow<AdapterCapabilities?>
    val isVirtual: StateFlow<Boolean>
        get() = FALSE_STATE
    val logs: Flow<String>

    suspend fun connect(macAddress: String)
    suspend fun disconnect()

    /**
     * Executes a single AT/ST/OBD/UDS command under a mutex, awaiting the '>' prompt.
     */
    suspend fun execute(
        command: String,
        timeoutMs: Long = BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS
    ): ElmResponse

    /**
     * Runs setup commands and streams monitor lines (ATMA / STMA).
     * Cancelling the returned Flow sends '\r' to exit monitor mode and drains to '>'.
     */
    fun stream(
        setupCommands: List<String>,
        monitorCommand: String,
        setupTimeoutMs: Long = BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS
    ): Flow<String>

    companion object {
        private val FALSE_STATE: StateFlow<Boolean> = MutableStateFlow(false)
    }
}
