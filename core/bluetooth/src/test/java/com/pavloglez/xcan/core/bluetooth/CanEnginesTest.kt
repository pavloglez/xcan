package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.bluetooth.internal.BusProfileSwitcher
import com.pavloglez.xcan.core.bluetooth.internal.CanMonitorSession
import com.pavloglez.xcan.core.bluetooth.internal.CanTransmitter
import com.pavloglez.xcan.core.bluetooth.internal.EcuDiscoveryEngine
import com.pavloglez.xcan.core.bluetooth.internal.UdsClient
import com.pavloglez.xcan.core.can.UdsCodec
import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.AdapterChipset
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.DiscoveryEvent
import com.pavloglez.xcan.core.model.DiscoveryOptions
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.MonitorConfig
import com.pavloglez.xcan.core.model.MonitorMode
import com.pavloglez.xcan.core.model.MonitorWarning
import com.pavloglez.xcan.core.model.TxAuditRecord
import com.pavloglez.xcan.core.model.TxDecision
import com.pavloglez.xcan.core.model.TxDenialCode
import com.pavloglez.xcan.core.model.TxRequest
import com.pavloglez.xcan.core.model.UdsResponse
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CanEnginesTest {

    private class TestDispatcherProvider(private val dispatcher: TestDispatcher) : DispatcherProvider {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
    }

    private class FakeElmTransport(
        capabilities: AdapterCapabilities = AdapterCapabilities(
            chipset = AdapterChipset.ELM327,
            elmVersion = "ELM327 v1.5"
        ),
        private val onExecute: (String) -> ElmResponse = { ElmResponse.Lines(listOf("OK")) },
        private val onStream: (List<String>, String) -> Flow<String> = { _, _ -> emptyFlow() }
    ) : ElmTransport {
        val executedCommands = mutableListOf<String>()
        val streamSetups = mutableListOf<Pair<List<String>, String>>()

        override val state: StateFlow<TransportState> = MutableStateFlow(TransportState.Ready)
        override val adapterCapabilities: StateFlow<AdapterCapabilities?> = MutableStateFlow(capabilities)
        override val logs: Flow<String> = emptyFlow()

        override suspend fun connect(macAddress: String) = Unit
        override suspend fun disconnect() = Unit

        override suspend fun execute(command: String, timeoutMs: Long): ElmResponse {
            executedCommands.add(command)
            return onExecute(command)
        }

        override fun stream(
            setupCommands: List<String>,
            monitorCommand: String,
            setupTimeoutMs: Long
        ): Flow<String> {
            streamSetups.add(setupCommands to monitorCommand)
            return onStream(setupCommands, monitorCommand)
        }
    }

    @Test
    fun `EcuDiscoveryEngine discovers multiple ECUs, reads VIN, and restores OBD defaults`() = runTest {
        val transport = FakeElmTransport(
            onExecute = { cmd ->
                when (cmd) {
                    "0100" -> ElmResponse.Lines(
                        listOf(
                            "7E8064100BE3EB813",
                            "7E906410080000000"
                        )
                    )
                    // 22F190 -> VIN "1HGCM82633A004352" split across ISO-TP FF + 2 CFs
                    "22F190" -> ElmResponse.Lines(
                        listOf(
                            "7E8101462F190314847",
                            "7E821434D3832363333",
                            "7E82241303034333532"
                        )
                    )
                    "1902FF" -> ElmResponse.Lines(listOf("7E8075902FF01330008"))
                    else -> ElmResponse.Lines(listOf("OK"))
                }
            }
        )

        val switcher = BusProfileSwitcher(transport)
        val udsClient = UdsClient(transport)
        val engine = EcuDiscoveryEngine(transport, switcher, udsClient)

        val events = engine.discover(
            DiscoveryOptions(
                busProfile = CanBusProfile.HS_CAN_11_500,
                deepPhysicalSweep = false,
                queryIdentityDids = true,
                queryUdsDtcs = true
            )
        ).toList()

        val done = events.filterIsInstance<DiscoveryEvent.Done>().single()
        assertEquals(2, done.ecus.size)
        val ecm = done.ecus.first { it.responseId == 0x7E8 }
        assertEquals(0x7E0, ecm.requestId)
        assertEquals("1HGCM82633A004352", ecm.vin)
        assertEquals(1, ecm.dtcCount)
        assertEquals("P0133", ecm.dtcs.single().code)
        // Verify restoreObdDefaults ran in finally
        assertTrue(transport.executedCommands.contains("ATH0"))
        assertTrue(transport.executedCommands.contains("ATSP0"))
    }

    @Test
    fun `BusProfileSwitcher rejects MS-CAN on non-STN adapter and uses STP51 on STN`() = runTest {
        val elmTransport = FakeElmTransport()
        val elmSwitcher = BusProfileSwitcher(elmTransport)
        assertTrue(elmSwitcher.applyProfile(CanBusProfile.MS_CAN_125).isFailure)

        val stnTransport = FakeElmTransport(
            capabilities = AdapterCapabilities(
                chipset = AdapterChipset.STN,
                stnVersion = "STN2255 v5.6.5",
                supportsStma = true,
                supportsSecondaryCan = true,
                supportsStpx = true
            )
        )
        val stnSwitcher = BusProfileSwitcher(stnTransport)
        assertTrue(stnSwitcher.applyProfile(CanBusProfile.MS_CAN_125).isSuccess)
        assertEquals("STP51", stnTransport.executedCommands.first())
    }

    @Test
    fun `CanMonitorSession detects filtered diagnostic gateway on silent ATMA`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val transport = FakeElmTransport(
            onExecute = { cmd ->
                if (cmd == "0100") ElmResponse.Lines(listOf("7E8064100BE3EB813"))
                else ElmResponse.Lines(listOf("OK"))
            },
            onStream = { _, _ ->
                // Silent bus — suspends until cancelled by gateway probe window
                flow { kotlinx.coroutines.awaitCancellation() }
            }
        )

        val session = CanMonitorSession(
            transport = transport,
            busProfileSwitcher = BusProfileSwitcher(transport),
            udsClient = UdsClient(transport),
            dispatcherProvider = TestDispatcherProvider(dispatcher)
        )

        val warnings = mutableListOf<MonitorWarning>()
        val collectJob = launch(dispatcher) { session.warnings.collect { warnings.add(it) } }

        session.start(MonitorConfig(busProfile = CanBusProfile.HS_CAN_11_500, mode = MonitorMode.RAW_SNIFF))
        advanceTimeBy(BluetoothConstants.GATEWAY_PROBE_WINDOW_MS + 200L)
        runCurrent()

        assertEquals(GatewayStatus.FILTERED_GATEWAY, session.gatewayStatus.value)
        assertTrue(warnings.contains(MonitorWarning.FilteredGatewayDetected))
        session.stop()
        collectJob.cancel()
    }

    @Test
    fun `CanMonitorSession sharded sweep rotates hardware acceptance filters`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val transport = FakeElmTransport(
            onStream = { _, _ ->
                flow {
                    emit("12004AABBCCDD")
                    kotlinx.coroutines.awaitCancellation()
                }
            }
        )
        val session = CanMonitorSession(
            transport = transport,
            busProfileSwitcher = BusProfileSwitcher(transport),
            udsClient = UdsClient(transport),
            dispatcherProvider = TestDispatcherProvider(dispatcher)
        )

        session.start(
            MonitorConfig(
                busProfile = CanBusProfile.HS_CAN_11_500,
                mode = MonitorMode.SHARDED_SWEEP,
                shardWindowMs = 500L
            )
        )
        advanceTimeBy(1_200L)
        runCurrent()
        session.stop()
        runCurrent()

        assertTrue("Expected at least 2 shards to run", transport.streamSetups.size >= 2)
        assertTrue(transport.streamSetups[0].first.contains("ATCF000"))
        assertTrue(transport.streamSetups[0].first.contains("ATCM700"))
        assertTrue(transport.streamSetups[1].first.contains("ATCF100"))
    }

    @Test
    fun `CanTransmitter blocks disarmed or moving TX and logs audit events for both allowed and denied`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var speedHex = "410D00" // 0 km/h
        val transport = FakeElmTransport(
            onExecute = { cmd ->
                when (cmd) {
                    "010D" -> ElmResponse.Lines(listOf(speedHex))
                    "3E00" -> ElmResponse.Lines(listOf("7E8027E00"))
                    else -> ElmResponse.Lines(listOf("OK"))
                }
            }
        )
        val transmitter = CanTransmitter(
            transport = transport,
            udsClient = UdsClient(transport),
            busProfileSwitcher = BusProfileSwitcher(transport)
        )
        val audits = mutableListOf<TxAuditRecord>()
        val auditJob = launch(dispatcher) { transmitter.auditEvents.collect { audits.add(it) } }
        runCurrent()

        val req = TxRequest.UdsCommand(0x7E0, 0x7E8, false, UdsCodec.SID_TESTER_PRESENT, listOf(0x00))

        // 1. Disarmed -> Denied
        val r1 = transmitter.transmit(req, nowMs = 1_000L)
        assertEquals(TxDenialCode.DISARMED, (r1.decision as TxDecision.Denied).code)

        // 2. Arm with exact token, vehicle stopped -> Allowed & UDS Positive
        assertTrue(transmitter.arm("ARM"))
        val r2 = transmitter.transmit(req, nowMs = 2_500L)
        assertEquals(TxDecision.Allowed, r2.decision)
        assertTrue(r2.udsResponse is UdsResponse.Positive)

        // 3. Vehicle moving (0x20 = 32 km/h) -> Denied
        speedHex = "410D20"
        val r3 = transmitter.transmit(req, nowMs = 4_000L)
        assertEquals(TxDenialCode.VEHICLE_MOVING, (r3.decision as TxDecision.Denied).code)

        runCurrent()
        assertEquals(3, audits.size)
        assertEquals(listOf(false, true, false), audits.map { it.allowed })
        auditJob.cancel()
    }
}
