package com.pavloglez.xcan.core.bluetooth.internal.virtual

import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.internal.BleLink
import com.pavloglez.xcan.core.bluetooth.internal.DiscoveredGattService
import com.pavloglez.xcan.core.bluetooth.internal.GattProfile
import com.pavloglez.xcan.core.can.UdsCodec
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.StandardPid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * In-process BLE GATT link emulating an STN2255 / ELM327 v1.4b transponder
 * wired to [VirtualVehicleEngine].
 */
internal class VirtualElmBleLink(
    private val scope: CoroutineScope,
    private val engine: VirtualVehicleEngine,
    private val dispatcherProvider: DispatcherProvider,
    private val simulateLatency: Boolean = true
) : BleLink {

    private val _isDisconnected = MutableStateFlow(false)
    override val isDisconnected: Flow<Boolean> = _isDisconnected

    private var rxChannel = Channel<ByteArray>(Channel.UNLIMITED)

    private var monitorJob: Job? = null

    // Emulated ELM327 / STN adapter state registers
    private var headersOn: Boolean = false
    private var spacesOn: Boolean = false
    private var autoFormatOn: Boolean = true
    private var activeProfile: CanBusProfile = CanBusProfile.HS_CAN_11_500
    private var canPriorityByteHex: String = "18"
    private var txHeaderHex: String = "7DF"
    private var rxFilterId: Int? = null
    private var rxFilterMask: Int? = null

    override suspend fun connect() {
        rxChannel = Channel(Channel.UNLIMITED)
        _isDisconnected.value = false
        resetRegisters()
        engine.startSession()
    }

    override suspend fun disconnect() {
        stopMonitoringJob()
        engine.stopSession()
        _isDisconnected.value = true
        rxChannel.close()
    }

    override fun discoveredServices(): List<DiscoveredGattService> = listOf(
        DiscoveredGattService(
            serviceUuid = "000018F0-0000-1000-8000-00805F9B34FB",
            characteristicUuids = listOf(
                "00002AF0-0000-1000-8000-00805F9B34FB",
                "00002AF1-0000-1000-8000-00805F9B34FB"
            )
        )
    )

    override fun observe(profile: GattProfile): Flow<ByteArray> = rxChannel.receiveAsFlow()

    override suspend fun write(profile: GattProfile, data: ByteArray) {
        val rawText = String(data, Charsets.US_ASCII)
        val cmd = rawText.trimEnd('\r', '\n').trim()

        // Any character received while ATMA / STMA is active interrupts monitoring
        if (monitorJob?.isActive == true) {
            stopMonitoringJob()
            emitResponse("STOPPED\r>")
            return
        }

        if (simulateLatency) {
            delay(BluetoothConstants.VIRTUAL_COMMAND_LATENCY_MS)
        }

        val upper = cmd.uppercase(Locale.US)
        if (upper == BluetoothConstants.CMD_MONITOR_ALL_ELM || upper == BluetoothConstants.CMD_MONITOR_ALL_STN) {
            startMonitoringStream()
            return
        }

        val responseLines = handleCommand(upper)
        val formatted = responseLines.joinToString("\r") + "\r>"
        emitResponse(formatted)
    }

    private fun handleCommand(cmd: String): List<String> {
        if (cmd.isEmpty()) return listOf("OK")
        val compact = cmd.replace(" ", "")

        return when {
            compact == "ATZ" -> {
                resetRegisters()
                listOf("ELM327 v1.4b")
            }
            compact == "ATD" -> {
                resetRegisters()
                listOf("OK")
            }
            compact == "ATI" -> listOf("ELM327 v1.4b")
            compact == "STI" -> listOf("STN2255 v5.6.5")
            compact == "STDI" -> listOf(BluetoothConstants.VIRTUAL_ADAPTER_NAME)
            compact == "ATDP" -> listOf(describeProtocol())
            compact == "ATDPN" -> listOf(describeProtocolNumber())
            compact == "ATRV" -> {
                val volts = engine.sampleSnapshot().pidValues[StandardPid.CONTROL_MODULE_VOLTAGE] ?: 14.1f
                listOf(String.format(Locale.US, "%.1fV", volts))
            }
            compact == "ATE0" || compact == "ATE1" -> listOf("OK")
            compact == "ATL0" || compact == "ATL1" -> listOf("OK")
            compact == "ATS0" -> {
                spacesOn = false
                listOf("OK")
            }
            compact == "ATS1" -> {
                spacesOn = true
                listOf("OK")
            }
            compact == "ATH0" -> {
                headersOn = false
                listOf("OK")
            }
            compact == "ATH1" -> {
                headersOn = true
                listOf("OK")
            }
            compact == "ATD0" || compact == "ATD1" -> listOf("OK")
            compact == "ATCAF0" -> {
                autoFormatOn = false
                listOf("OK")
            }
            compact == "ATCAF1" -> {
                autoFormatOn = true
                listOf("OK")
            }
            compact == "ATAL" -> listOf("OK")
            compact.startsWith("ATST") -> listOf("OK")
            compact.startsWith("ATFC") -> listOf("OK")

            // Protocol switching (ELM ATSP & STN STP)
            compact == "ATSP0" -> {
                activeProfile = CanBusProfile.HS_CAN_11_500
                listOf("OK")
            }
            compact == "ATSP6" || compact == "STP33" -> {
                activeProfile = CanBusProfile.HS_CAN_11_500
                listOf("OK")
            }
            compact == "ATSP7" || compact == "STP34" -> {
                activeProfile = CanBusProfile.HS_CAN_29_500
                listOf("OK")
            }
            compact == "ATSP8" || compact == "STP35" -> {
                activeProfile = CanBusProfile.HS_CAN_11_250
                listOf("OK")
            }
            compact == "ATSP9" || compact == "STP36" -> {
                activeProfile = CanBusProfile.HS_CAN_29_250
                listOf("OK")
            }
            compact == "STP51" -> {
                activeProfile = CanBusProfile.MS_CAN_125
                listOf("OK")
            }
            compact == "STP61" -> {
                activeProfile = CanBusProfile.SW_CAN_33
                listOf("OK")
            }

            // Addressing & hardware filters
            compact.startsWith("ATCP") -> {
                canPriorityByteHex = compact.removePrefix("ATCP").take(2).ifEmpty { "18" }
                listOf("OK")
            }
            compact.startsWith("ATSH") -> {
                txHeaderHex = compact.removePrefix("ATSH").ifEmpty { "7DF" }
                listOf("OK")
            }
            compact == "ATCRA" || compact == "STFAC" -> {
                rxFilterId = null
                rxFilterMask = null
                listOf("OK")
            }
            compact.startsWith("ATCRA") -> {
                val hex = compact.removePrefix("ATCRA")
                rxFilterId = hex.toLongOrNull(16)?.toInt()
                rxFilterMask = if (activeProfile.isExtended || hex.length > 3) 0x1FFFFFFF else 0x7FF
                listOf("OK")
            }
            compact.startsWith("ATCF") -> {
                rxFilterId = compact.removePrefix("ATCF").toLongOrNull(16)?.toInt()
                listOf("OK")
            }
            compact.startsWith("ATCM") -> {
                rxFilterMask = compact.removePrefix("ATCM").toLongOrNull(16)?.toInt()
                listOf("OK")
            }
            compact.startsWith("STFAP") -> {
                val parts = compact.removePrefix("STFAP").split(",")
                if (parts.size == 2) {
                    rxFilterId = parts[0].toLongOrNull(16)?.toInt()
                    rxFilterMask = parts[1].toLongOrNull(16)?.toInt()
                }
                listOf("OK")
            }

            // STN raw frame transmit: STPXH:<ID>,D:<DATA>
            compact.startsWith("STPX") -> handleStpx(compact)

            // Raw CAN frame transmit when autoFormatOn == false
            !autoFormatOn && headersOn -> listOf("OK")

            // OBD-II & UDS hex requests
            else -> handleObdOrUdsCommand(compact)
        }
    }

    private fun handleObdOrUdsCommand(compactHex: String): List<String> {
        // 1. PID Discovery Bitmaps (0100..01A0)
        PidEncoder.allDiscoveryBlocks[compactHex]?.let { block ->
            return if (headersOn) {
                val isExt = activeProfile.isExtended
                engine.ecus
                    .filter { it.respondsToBroadcastObd }
                    .mapNotNull { ecu ->
                        val respId = if (isExt) ecu.responseId29 else ecu.responseId11
                        val payloadBytes = hexToBytes(block.unframedResponse)
                        PidEncoder.encodeIsoTpFrames(respId, isExt, payloadBytes).firstOrNull()
                    }
            } else {
                listOf(block.unframedResponse)
            }
        }

        // 2. Mode 01 PID 01 (I/M Readiness)
        if (compactHex == BluetoothConstants.CMD_READINESS_STATUS) {
            return wrapObdResponse(engine.encodeReadinessHex())
        }

        // 3. Mode 01 Live Sensor PIDs (01XX)
        if (compactHex.length == 4 && compactHex.startsWith("01")) {
            val pidHex = compactHex.substring(2, 4)
            val stdPid = StandardPid.fromHex(pidHex) ?: return listOf("NO DATA")
            val snapshot = engine.sampleSnapshot()
            val value = snapshot.pidValues[stdPid] ?: return listOf("NO DATA")
            return wrapObdResponse(PidEncoder.encodeMode01(stdPid, value))
        }

        // 4. Mode 02 Freeze Frame (02XX00 / 02XX)
        if (compactHex.startsWith("02") && (compactHex.length == 4 || compactHex.length == 6)) {
            val encoded = engine.encodeFreezeFrameResponse(compactHex)
            return if (encoded == "NO DATA") listOf("NO DATA") else wrapObdResponse(encoded)
        }

        // 5. Mode 03 / 07 / 0A DTC Queries
        if (compactHex == BluetoothConstants.CMD_REQUEST_STORED_DTCS) {
            return listOf(PidEncoder.encodeDtcMode("43", engine.storedDtcs()))
        }
        if (compactHex == BluetoothConstants.CMD_REQUEST_PENDING_DTCS) {
            return listOf(PidEncoder.encodeDtcMode("47", engine.pendingDtcs()))
        }
        if (compactHex == BluetoothConstants.CMD_REQUEST_PERMANENT_DTCS) {
            return listOf(PidEncoder.encodeDtcMode("4A", engine.permanentDtcs()))
        }

        // 6. Mode 04 Clear DTCs
        if (compactHex == BluetoothConstants.CMD_CLEAR_DTCS) {
            engine.clearFaults()
            return listOf("44")
        }

        // 7. UDS Services (TesterPresent 3E, ReadDataById 22, ReadDTCInfo 19, Session 10, ClearDTC 14, Routine 31)
        return handleUdsHex(compactHex)
    }

    private fun handleUdsHex(compactHex: String): List<String> {
        if (compactHex.length < 2 || compactHex.length % 2 != 0) return listOf("?")
        val isExt = activeProfile.isExtended
        val targetEcu = resolveTargetEcu(isExt) ?: return listOf("NO DATA")
        val respId = if (isExt) targetEcu.responseId29 else targetEcu.responseId11

        val sid = compactHex.substring(0, 2).toIntOrNull(16) ?: return listOf("?")
        val responsePayload: ByteArray = when (sid) {
            UdsCodec.SID_TESTER_PRESENT -> {
                val sub = if (compactHex.length >= 4) compactHex.substring(2, 4).toIntOrNull(16) ?: 0 else 0
                if ((sub and 0x80) != 0) return listOf("NO DATA")
                byteArrayOf(0x7E, (sub and 0x7F).toByte())
            }
            UdsCodec.SID_DIAGNOSTIC_SESSION_CONTROL -> {
                val sub = if (compactHex.length >= 4) compactHex.substring(2, 4).toIntOrNull(16) ?: 1 else 1
                byteArrayOf(0x50, sub.toByte(), 0x00, 0x32, 0x01, 0xF4.toByte())
            }
            UdsCodec.SID_READ_DATA_BY_ID -> {
                if (compactHex.length < 6) {
                    byteArrayOf(0x7F, 0x22, 0x13)
                } else {
                    val did = compactHex.substring(2, 6).toIntOrNull(16) ?: 0
                    engine.buildUdsDidPayload(targetEcu, did)
                        ?: byteArrayOf(0x7F, 0x22, 0x31) // requestOutOfRange
                }
            }
            UdsCodec.SID_READ_DTC_INFO -> {
                engine.buildUdsDtcReportPayload(targetEcu)
            }
            UdsCodec.SID_CLEAR_DTC -> {
                if (targetEcu.ownsPowertrainDtcs) engine.clearFaults()
                byteArrayOf(0x54)
            }
            UdsCodec.SID_ROUTINE_CONTROL -> {
                val sub = if (compactHex.length >= 4) compactHex.substring(2, 4).toIntOrNull(16) ?: 1 else 1
                val routineHi = if (compactHex.length >= 6) compactHex.substring(4, 6).toIntOrNull(16) ?: 0x02 else 0x02
                val routineLo = if (compactHex.length >= 8) compactHex.substring(6, 8).toIntOrNull(16) ?: 0x03 else 0x03
                byteArrayOf(0x71, sub.toByte(), routineHi.toByte(), routineLo.toByte(), 0x00)
            }
            UdsCodec.SID_ECU_RESET -> {
                val sub = if (compactHex.length >= 4) compactHex.substring(2, 4).toIntOrNull(16) ?: 1 else 1
                byteArrayOf(0x51, sub.toByte())
            }
            UdsCodec.SID_SECURITY_ACCESS, UdsCodec.SID_WRITE_DATA_BY_ID -> {
                byteArrayOf(0x7F, sid.toByte(), 0x33) // securityAccessDenied
            }
            else -> return listOf("NO DATA")
        }

        return if (headersOn) {
            PidEncoder.encodeIsoTpFrames(respId, isExt, responsePayload)
        } else {
            listOf(PidEncoder.bytesToHex(responsePayload))
        }
    }

    private fun handleStpx(compact: String): List<String> {
        // Format after space stripping: STPXH:<ID>,D:<DATA>
        val afterPrefix = compact.removePrefix("STPX")
        val hPart = afterPrefix.substringAfter("H:", "").substringBefore(",")
        val isExt = activeProfile.isExtended || hPart.length > 3
        val reqId = hPart.toLongOrNull(16)?.toInt() ?: return listOf("OK")
        val matchingEcu = engine.ecus.find {
            if (isExt) it.requestId29 == reqId else it.requestId11 == reqId
        }
        return if (matchingEcu != null) {
            val respId = if (isExt) matchingEcu.responseId29 else matchingEcu.responseId11
            PidEncoder.encodeIsoTpFrames(respId, isExt, byteArrayOf(0x7E, 0x00))
        } else {
            listOf("OK")
        }
    }

    private fun startMonitoringStream() {
        stopMonitoringJob()
        val isExt = activeProfile.isExtended
        val filterId = rxFilterId
        val filterMask = rxFilterMask
        monitorJob = scope.launch(dispatcherProvider.io) {
            var tick = 0L
            while (isActive) {
                val snap = engine.sampleSnapshot()
                val batch = buildLiveCanBusBurst(snap, isExt, tick)
                tick++
                for ((id, payload) in batch) {
                    if (!passesFilter(id, filterId, filterMask)) continue
                    val line = PidEncoder.encodePackedCanFrame(id, isExt, payload) + "\r"
                    emitResponse(line)
                }
                delay(BluetoothConstants.VIRTUAL_CAN_FRAME_INTERVAL_MS * 3) // ~3 frames per 60ms = ~50 fps
            }
        }
    }

    private fun buildLiveCanBusBurst(
        snap: VirtualTelemetrySnapshot,
        isExtended: Boolean,
        tick: Long
    ): List<Pair<Int, ByteArray>> {
        val rpmRaw = ((snap.pidValues[StandardPid.ENGINE_RPM] ?: 820f) * 4f).roundToInt().coerceIn(0, 0xFFFF)
        val speedRaw = ((snap.pidValues[StandardPid.VEHICLE_SPEED] ?: 0f) * 100f).roundToInt().coerceIn(0, 0xFFFF)
        val tpsRaw = ((snap.pidValues[StandardPid.THROTTLE_POSITION] ?: 12f) * 2.55f).roundToInt().coerceIn(0, 255)
        val loadRaw = ((snap.pidValues[StandardPid.ENGINE_LOAD] ?: 18f) * 2.55f).roundToInt().coerceIn(0, 255)
        val ectRaw = ((snap.pidValues[StandardPid.COOLANT_TEMP] ?: 88f) + 40f).roundToInt().coerceIn(0, 255)
        val oilRaw = ((snap.pidValues[StandardPid.ENGINE_OIL_TEMP] ?: 94f) + 40f).roundToInt().coerceIn(0, 255)
        val gearRaw = (snap.pidValues[StandardPid.ACTUAL_GEAR] ?: 0f).roundToInt().coerceIn(0, 6)
        val steerRaw = ((snap.motion.lateralG * 900f) + 0x8000).roundToInt().coerceIn(0, 0xFFFF)
        val counter = (tick and 0xFFL).toInt()

        fun canId(std11: Int): Int = if (isExtended) (0x18FF0000 or (std11 shl 4) or 0x01) else std11

        val fastPowertrain = canId(0x130) to byteArrayOf(
            ((rpmRaw ushr 8) and 0xFF).toByte(),
            (rpmRaw and 0xFF).toByte(),
            tpsRaw.toByte(),
            loadRaw.toByte(),
            gearRaw.toByte(),
            0x10,
            0x00,
            counter.toByte()
        )
        val chassisWheels = canId(0x201) to byteArrayOf(
            ((speedRaw ushr 8) and 0xFF).toByte(),
            (speedRaw and 0xFF).toByte(),
            ((speedRaw ushr 8) and 0xFF).toByte(),
            (speedRaw and 0xFF).toByte(),
            ((steerRaw ushr 8) and 0xFF).toByte(),
            (steerRaw and 0xFF).toByte(),
            0x04,
            counter.toByte()
        )
        val rotatingFrame = when ((tick % 5L).toInt()) {
            0 -> canId(0x0C4) to byteArrayOf(
                ((steerRaw ushr 8) and 0xFF).toByte(),
                (steerRaw and 0xFF).toByte(),
                0x80.toByte(),
                0x00,
                0x12,
                0x40,
                0x00,
                counter.toByte()
            )
            1 -> canId(0x231) to byteArrayOf(
                (gearRaw shl 4).toByte(),
                loadRaw.toByte(),
                tpsRaw.toByte(),
                0x20,
                0x00,
                0x01,
                0x00,
                counter.toByte()
            )
            2 -> canId(0x3B0) to byteArrayOf(
                ectRaw.toByte(),
                oilRaw.toByte(),
                0x3E,
                0x65,
                0x00,
                0x00,
                0x00,
                counter.toByte()
            )
            3 -> canId(0x420) to byteArrayOf(
                0x8D.toByte(),
                0x14,
                0x01,
                0x00,
                0x55,
                0xAA.toByte(),
                0x00,
                counter.toByte()
            )
            else -> canId(0x510) to byteArrayOf(
                0x06,
                0x88.toByte(),
                0x7A,
                0xBE.toByte(),
                0x00,
                0x00,
                0x00,
                counter.toByte()
            )
        }
        return listOf(fastPowertrain, chassisWheels, rotatingFrame)
    }

    private fun passesFilter(id: Int, filterId: Int?, mask: Int?): Boolean {
        if (filterId == null || mask == null) return true
        return (id and mask) == (filterId and mask)
    }

    private fun resolveTargetEcu(isExtended: Boolean): VirtualEcuDescriptor? {
        if (!isExtended) {
            val reqId = txHeaderHex.toIntOrNull(16) ?: 0x7DF
            if (reqId == 0x7DF) return engine.ecus.first()
            return engine.ecus.find { it.requestId11 == reqId }
        }
        val full29 = "${canPriorityByteHex.padStart(2, '0')}${txHeaderHex.padStart(6, '0')}".toLongOrNull(16)?.toInt()
            ?: return engine.ecus.first()
        if (full29 == 0x18DB33F1) return engine.ecus.first()
        return engine.ecus.find { it.requestId29 == full29 }
    }

    private fun wrapObdResponse(unframedHex: String): List<String> {
        if (!headersOn) return listOf(unframedHex)
        val isExt = activeProfile.isExtended
        val ecm = engine.ecus.first()
        val respId = if (isExt) ecm.responseId29 else ecm.responseId11
        return PidEncoder.encodeIsoTpFrames(respId, isExt, hexToBytes(unframedHex))
    }

    private fun describeProtocol(): String = when (activeProfile) {
        CanBusProfile.AUTO, CanBusProfile.HS_CAN_11_500 -> "AUTO, SIM ISO 15765-4 (CAN 11/500)"
        CanBusProfile.HS_CAN_29_500 -> "SIM ISO 15765-4 (CAN 29/500)"
        CanBusProfile.HS_CAN_11_250 -> "SIM ISO 15765-4 (CAN 11/250)"
        CanBusProfile.HS_CAN_29_250 -> "SIM ISO 15765-4 (CAN 29/250)"
        CanBusProfile.MS_CAN_125 -> "SIM MS-CAN (11/125)"
        CanBusProfile.SW_CAN_33 -> "SIM SW-CAN (11/33.3)"
    }

    private fun describeProtocolNumber(): String = when (activeProfile) {
        CanBusProfile.AUTO, CanBusProfile.HS_CAN_11_500 -> "A6"
        CanBusProfile.HS_CAN_29_500 -> "A7"
        CanBusProfile.HS_CAN_11_250 -> "A8"
        CanBusProfile.HS_CAN_29_250 -> "A9"
        CanBusProfile.MS_CAN_125, CanBusProfile.SW_CAN_33 -> "A6"
    }

    private fun resetRegisters() {
        headersOn = false
        spacesOn = false
        autoFormatOn = true
        activeProfile = CanBusProfile.HS_CAN_11_500
        canPriorityByteHex = "18"
        txHeaderHex = "7DF"
        rxFilterId = null
        rxFilterMask = null
    }

    private fun stopMonitoringJob() {
        monitorJob?.cancel()
        monitorJob = null
    }

    private fun emitResponse(ascii: String) {
        rxChannel.trySend(ascii.toByteArray(Charsets.US_ASCII))
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "")
        return ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }
}
