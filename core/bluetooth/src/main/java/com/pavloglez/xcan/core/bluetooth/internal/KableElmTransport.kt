package com.pavloglez.xcan.core.bluetooth.internal

import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.ElmResponse
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.bluetooth.TransportState
import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.AdapterChipset
import com.pavloglez.xcan.core.model.DispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KableElmTransport @Inject constructor(
    private val linkFactory: BleLinkFactory,
    private val dispatcherProvider: DispatcherProvider
) : ElmTransport {

    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val commandMutex = Mutex()
    private val tokenChannel = Channel<ElmToken>(capacity = Channel.UNLIMITED)
    private val assembler = ElmLineAssembler()

    private val _state = MutableStateFlow<TransportState>(TransportState.Disconnected)
    override val state: StateFlow<TransportState> = _state.asStateFlow()

    private val _adapterCapabilities = MutableStateFlow<AdapterCapabilities?>(null)
    override val adapterCapabilities: StateFlow<AdapterCapabilities?> = _adapterCapabilities.asStateFlow()

    private val _isVirtual = MutableStateFlow(false)
    override val isVirtual: StateFlow<Boolean> = _isVirtual.asStateFlow()

    private val _logs = MutableSharedFlow<String>(extraBufferCapacity = BluetoothConstants.LOG_BUFFER_CAPACITY)
    override val logs: Flow<String> = _logs.asSharedFlow()

    private var activeLink: BleLink? = null
    private var activeProfile: GattProfile = GattProfileResolver.DEFAULT_PROFILE
    private var rxJob: Job? = null
    private var disconnectMonitorJob: Job? = null

    private fun log(message: String) {
        _logs.tryEmit(message)
    }

    private fun maskMac(mac: String): String {
        return if (mac.length >= BluetoothConstants.MAC_UNMASKED_CHARS) {
            BluetoothConstants.MAC_MASK_PREFIX + mac.takeLast(BluetoothConstants.MAC_UNMASKED_CHARS)
        } else {
            mac
        }
    }

    override suspend fun connect(macAddress: String) {
        withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                teardownInternal()
                val virtual = macAddress == BluetoothConstants.VIRTUAL_ADAPTER_ADDRESS
                _isVirtual.value = virtual
                _state.value = TransportState.Initializing
                if (virtual) {
                    log("Connecting to ${BluetoothConstants.VIRTUAL_ADAPTER_NAME}...")
                } else {
                    log("Connecting to adapter ${maskMac(macAddress)}...")
                }

                val link = linkFactory.create(scope, macAddress)
                var attempt = 0
                var connected = false
                while (attempt < BluetoothConstants.MAX_CONNECT_RETRIES) {
                    try {
                        link.connect()
                        connected = true
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        attempt++
                        log("BLE connect attempt $attempt failed: ${e.message}")
                        if (attempt >= BluetoothConstants.MAX_CONNECT_RETRIES) {
                            _state.value = TransportState.Error("Failed to connect: ${e.message}")
                            return@withLock
                        }
                        delay(
                            minOf(
                                attempt * BluetoothConstants.BACKOFF_STEP_MS,
                                BluetoothConstants.MAX_BACKOFF_DELAY_MS
                            )
                        )
                    }
                }
                if (!connected) return@withLock

                activeLink = link
                activeProfile = GattProfileResolver.resolve(link.discoveredServices())
                log("BLE link up. GATT profile: ${activeProfile.name}")

                startRxCollector(link, activeProfile)
                startDisconnectMonitor(link)

                // Handshake sequence: await '>' after every command before marking Ready
                val initOk = initializeAdapterLocked(link, activeProfile)
                if (initOk) {
                    _state.value = TransportState.Ready
                    val caps = _adapterCapabilities.value
                    log("Adapter ready: ${caps?.chipset ?: AdapterChipset.UNKNOWN} (${caps?.elmVersion.orEmpty()})")
                } else {
                    log("Adapter initialization failed.")
                    teardownInternal()
                    _state.value = TransportState.Error("ELM327 initialization failed")
                }
            }
        }
    }

    override suspend fun disconnect() {
        withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                teardownInternal()
                _state.value = TransportState.Disconnected
                log("Disconnected from adapter.")
            }
        }
    }

    override suspend fun execute(command: String, timeoutMs: Long): ElmResponse {
        return withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                val current = _state.value
                if (current != TransportState.Ready && current != TransportState.Initializing) {
                    return@withLock ElmResponse.Error("NOT_READY")
                }
                val link = activeLink ?: return@withLock ElmResponse.Error("NO_LINK")
                executeLocked(link, activeProfile, command, timeoutMs)
            }
        }
    }

    override fun stream(
        setupCommands: List<String>,
        monitorCommand: String,
        setupTimeoutMs: Long
    ): Flow<String> = channelFlow {
        withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                val link = activeLink
                if (link == null || _state.value != TransportState.Ready) {
                    throw IllegalStateException("Transport not ready for monitoring")
                }

                for (cmd in setupCommands) {
                    val res = executeLocked(link, activeProfile, cmd, setupTimeoutMs)
                    if (res is ElmResponse.Timeout) {
                        throw IllegalStateException("Monitor setup timed out on $cmd")
                    }
                }

                drainPendingTokens()
                _state.value = TransportState.Monitoring
                log("TX(stream): $monitorCommand")

                try {
                    link.write(activeProfile, "$monitorCommand\r".toByteArray(Charsets.US_ASCII))
                    while (true) {
                        when (val token = tokenChannel.receive()) {
                            is ElmToken.Line -> {
                                val trimmed = token.text.trim()
                                if (trimmed.isNotEmpty() && !trimmed.equals(monitorCommand, ignoreCase = true)) {
                                    send(trimmed)
                                }
                            }
                            ElmToken.Prompt -> {
                                // Monitor exited spontaneously (e.g. BUFFER FULL / STOPPED)
                                break
                            }
                        }
                    }
                } finally {
                    withContext(NonCancellable) {
                        stopMonitorLocked(link, activeProfile)
                        if (activeLink === link && _state.value == TransportState.Monitoring) {
                            _state.value = TransportState.Ready
                        }
                    }
                }
            }
        }
    }

    private fun startRxCollector(link: BleLink, profile: GattProfile) {
        rxJob?.cancel()
        assembler.clear()
        drainPendingTokens()
        rxJob = scope.launch {
            try {
                link.observe(profile).collect { bytes ->
                    val tokens = assembler.feed(bytes)
                    for (token in tokens) {
                        tokenChannel.trySend(token)
                    }
                }
            } catch (_: CancellationException) {
                // Expected on disconnect
            } catch (e: Exception) {
                log("RX stream error: ${e.message}")
            }
        }
    }

    private fun startDisconnectMonitor(link: BleLink) {
        disconnectMonitorJob?.cancel()
        disconnectMonitorJob = scope.launch {
            try {
                link.isDisconnected.first { it }
                if (activeLink === link) {
                    log("Lost BLE connection to adapter.")
                    activeLink = null
                    rxJob?.cancel()
                    _adapterCapabilities.value = null
                    _isVirtual.value = false
                    _state.value = TransportState.Disconnected
                }
            } catch (_: CancellationException) {
                // Expected on manual disconnect
            }
        }
    }

    private suspend fun initializeAdapterLocked(link: BleLink, profile: GattProfile): Boolean {
        // Send reset; wait slightly longer because ATZ reboots the MCU
        val resetRes = executeLocked(link, profile, BluetoothConstants.CMD_RESET, timeoutMs = 3_000L)
        if (resetRes is ElmResponse.Timeout) {
            // Try one wake-up carriage return + ATZ retry for sleepy adapters
            val retry = executeLocked(link, profile, BluetoothConstants.CMD_RESET, timeoutMs = 3_000L)
            if (retry is ElmResponse.Timeout) return false
        }

        executeLocked(link, profile, BluetoothConstants.CMD_ECHO_OFF)
        executeLocked(link, profile, BluetoothConstants.CMD_LINEFEEDS_OFF)
        executeLocked(link, profile, BluetoothConstants.CMD_SPACES_OFF)
        executeLocked(link, profile, BluetoothConstants.CMD_HEADERS_OFF)
        executeLocked(link, profile, BluetoothConstants.CMD_AUTO_PROTOCOL)

        // Probe chipset capabilities (ELM327 vs STN)
        val elmVersion = when (val r = executeLocked(link, profile, BluetoothConstants.CMD_VERSION_ELM)) {
            is ElmResponse.Lines -> r.lines.firstOrNull().orEmpty()
            else -> ""
        }
        val stnVersion = when (val r = executeLocked(link, profile, BluetoothConstants.CMD_VERSION_STN)) {
            is ElmResponse.Lines -> r.lines.firstOrNull()?.takeIf {
                it.contains("STN", ignoreCase = true)
            }
            else -> null
        }
        val isStn = stnVersion != null
        val deviceDesc = if (isStn) {
            when (val r = executeLocked(link, profile, BluetoothConstants.CMD_DEVICE_ID_STN)) {
                is ElmResponse.Lines -> r.lines.firstOrNull()
                else -> null
            }
        } else {
            null
        }

        val chipset = when {
            isStn -> AdapterChipset.STN
            elmVersion.isNotEmpty() -> AdapterChipset.ELM327
            else -> AdapterChipset.UNKNOWN
        }

        // STN1170 / STN2120 / STN2255 support MS-CAN & SW-CAN hardware pin switching
        val supportsSecondaryCan = isStn && (
            stnVersion.contains("1170", ignoreCase = true) ||
                stnVersion.contains("2120", ignoreCase = true) ||
                stnVersion.contains("2255", ignoreCase = true) ||
                deviceDesc?.contains("MX", ignoreCase = true) == true ||
                deviceDesc?.contains("vLinker", ignoreCase = true) == true
            )

        _adapterCapabilities.value = AdapterCapabilities(
            chipset = chipset,
            elmVersion = elmVersion,
            stnVersion = stnVersion,
            deviceDescription = deviceDesc,
            supportsStma = isStn,
            supportsSecondaryCan = supportsSecondaryCan,
            supportsStpx = isStn,
            gattProfileName = profile.name
        )
        return true
    }

    private suspend fun executeLocked(
        link: BleLink,
        profile: GattProfile,
        command: String,
        timeoutMs: Long = BluetoothConstants.DEFAULT_COMMAND_TIMEOUT_MS
    ): ElmResponse {
        drainPendingTokens()
        log("TX: $command")
        try {
            link.write(profile, "$command\r".toByteArray(Charsets.US_ASCII))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("TX error on $command: ${e.message}")
            return ElmResponse.Error(e.message ?: "WRITE_FAILED")
        }

        val collectedLines = mutableListOf<String>()
        return try {
            withTimeout(timeoutMs) {
                while (true) {
                    when (val token = tokenChannel.receive()) {
                        is ElmToken.Line -> {
                            val text = token.text.trim()
                            if (text.isNotEmpty() &&
                                !text.equals(command, ignoreCase = true) &&
                                !text.equals(BluetoothConstants.ELM_SEARCHING, ignoreCase = true)
                            ) {
                                collectedLines.add(text)
                            }
                        }
                        ElmToken.Prompt -> break
                    }
                }
            }
            classifyResponse(collectedLines).also { response ->
                log("RX($command): $response")
            }
        } catch (_: TimeoutCancellationException) {
            log("RX($command): TIMEOUT (${timeoutMs}ms)")
            ElmResponse.Timeout
        }
    }

    private suspend fun stopMonitorLocked(link: BleLink, profile: GattProfile) {
        try {
            // Any character interrupts ATMA/STMA; '\r' is canonical.
            link.write(profile, "\r".toByteArray(Charsets.US_ASCII))
            withTimeoutOrNull(BluetoothConstants.MONITOR_STOP_TIMEOUT_MS) {
                while (true) {
                    val token = tokenChannel.receive()
                    if (token is ElmToken.Prompt) break
                }
            }
            drainPendingTokens()
        } catch (_: Exception) {
            // Link may already be closed
        }
    }

    private fun classifyResponse(lines: List<String>): ElmResponse {
        if (lines.isEmpty()) return ElmResponse.NoData
        val joinedUpper = lines.joinToString(" ").uppercase()
        if (lines.size == 1) {
            val single = lines[0].uppercase()
            if (single == BluetoothConstants.ELM_UNKNOWN_CMD) {
                return ElmResponse.Error(BluetoothConstants.ELM_UNKNOWN_CMD)
            }
            if (single.contains(BluetoothConstants.ELM_NO_DATA_SPACED) ||
                single.replace(" ", "") == BluetoothConstants.ELM_NO_DATA
            ) {
                return ElmResponse.NoData
            }
        }
        val errorTokens = listOf(
            BluetoothConstants.ELM_CAN_ERROR,
            BluetoothConstants.ELM_BUS_INIT_ERROR,
            BluetoothConstants.ELM_UNABLE_TO_CONNECT,
            BluetoothConstants.ELM_BUFFER_FULL
        )
        for (token in errorTokens) {
            if (joinedUpper.contains(token)) {
                return ElmResponse.Error(token)
            }
        }
        return ElmResponse.Lines(lines)
    }

    private fun drainPendingTokens() {
        while (tokenChannel.tryReceive().isSuccess) {
            // discard stale tokens
        }
    }

    private suspend fun teardownInternal() {
        disconnectMonitorJob?.cancel()
        disconnectMonitorJob = null
        rxJob?.cancel()
        rxJob = null
        val link = activeLink
        activeLink = null
        _adapterCapabilities.value = null
        _isVirtual.value = false
        assembler.clear()
        drainPendingTokens()
        if (link != null) {
            try {
                link.disconnect()
            } catch (_: Exception) {
                // Best-effort disconnect
            }
        }
    }
}
