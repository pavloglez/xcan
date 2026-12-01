package com.pavloglez.xcan.feature.canbus

import app.cash.turbine.test
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.data.CanBusRepository
import com.pavloglez.xcan.core.data.CanExportFormat
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.CanSessionSummary
import com.pavloglez.xcan.core.model.DiscoveryEvent
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.MonitorMode
import com.pavloglez.xcan.core.model.MonitorStats
import com.pavloglez.xcan.core.model.MonitorWarning
import com.pavloglez.xcan.core.model.TxDecision
import com.pavloglez.xcan.core.model.TxDenialCode
import com.pavloglez.xcan.core.model.TxResult
import com.pavloglez.xcan.feature.canbus.presentation.CanBusEffect
import com.pavloglez.xcan.feature.canbus.presentation.CanBusIntent
import com.pavloglez.xcan.feature.canbus.presentation.CanBusViewModel
import com.pavloglez.xcan.feature.canbus.presentation.DiscoveryStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CanBusViewModelTest {

    private lateinit var testDispatcher: TestDispatcher
    private lateinit var bleDataSource: BleDataSource
    private lateinit var repository: CanBusRepository
    private lateinit var warningsFlow: MutableSharedFlow<MonitorWarning>
    private lateinit var gatewayFlow: MutableStateFlow<GatewayStatus>

    private class TestDispatcherProvider(private val dispatcher: TestDispatcher) : DispatcherProvider {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
    }

    @Before
    fun setup() {
        testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)

        bleDataSource = mockk(relaxed = true)
        every { bleDataSource.connectionState } returns MutableStateFlow(ConnectionStatus.CONNECTED)

        warningsFlow = MutableSharedFlow(extraBufferCapacity = 8)
        gatewayFlow = MutableStateFlow(GatewayStatus.UNKNOWN)

        repository = mockk(relaxed = true)
        every { repository.adapterCapabilities } returns MutableStateFlow(null)
        every { repository.isMonitoring } returns MutableStateFlow(false)
        every { repository.isRecording } returns MutableStateFlow(false)
        every { repository.monitorStats } returns MutableStateFlow(MonitorStats())
        every { repository.gatewayStatus } returns gatewayFlow
        every { repository.isArmed } returns MutableStateFlow(false)
        every { repository.lastVerifiedSpeedKph } returns MutableStateFlow(0f)
        every { repository.liveFrames } returns emptyFlow()
        every { repository.liveDidReadings } returns emptyFlow()
        every { repository.monitorWarnings } returns warningsFlow
        every { repository.observeSavedEcus() } returns emptyFlow()
        every { repository.observeSessions() } returns emptyFlow()
        every { repository.observeTxAuditLogs() } returns emptyFlow()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `StartDiscovery updates ECU list and reaches Completed state`() = runTest {
        val ecm = EcuNode(0x7E0, 0x7E8, false, CanBusProfile.HS_CAN_11_500, name = "ECM", vin = "1HGCM82633A004352")
        every { repository.discoverEcus(any()) } returns flowOf(
            DiscoveryEvent.Progress(1, 1, "7DF"),
            DiscoveryEvent.Found(ecm),
            DiscoveryEvent.Done(listOf(ecm), CanBusProfile.HS_CAN_11_500)
        )

        val vm = CanBusViewModel(bleDataSource, repository, TestDispatcherProvider(testDispatcher))
        advanceUntilIdle()

        vm.onIntent(CanBusIntent.StartDiscovery)
        advanceUntilIdle()

        assertEquals(DiscoveryStatus.Completed, vm.state.value.discoveryStatus)
        assertEquals(1, vm.state.value.discoveredEcus.size)
        assertEquals("1HGCM82633A004352", vm.state.value.discoveredEcus.first().vin)
    }

    @Test
    fun `FilteredGatewayDetected displays banner and SwitchToGatewayUdsMode starts UDS polling`() = runTest {
        val vm = CanBusViewModel(bleDataSource, repository, TestDispatcherProvider(testDispatcher))
        advanceUntilIdle()

        gatewayFlow.value = GatewayStatus.FILTERED_GATEWAY
        warningsFlow.emit(MonitorWarning.FilteredGatewayDetected)
        advanceUntilIdle()

        assertNotNull(vm.state.value.monitorBannerMessage)
        assertTrue(vm.state.value.monitorBannerMessage.orEmpty().contains("Gateway", ignoreCase = true))

        vm.onIntent(CanBusIntent.SwitchToGatewayUdsMode)
        advanceUntilIdle()

        assertEquals(MonitorMode.GATEWAY_UDS_POLL, vm.state.value.monitorMode)
        verify { repository.startMonitor(match { it.mode == MonitorMode.GATEWAY_UDS_POLL }) }
    }

    @Test
    fun `SendTx emits snackbar effect when safety policy denies transmission`() = runTest {
        coEvery { repository.transmit(any()) } returns TxResult(
            decision = TxDecision.Denied("TX console is disarmed", TxDenialCode.DISARMED)
        )
        val vm = CanBusViewModel(bleDataSource, repository, TestDispatcherProvider(testDispatcher))
        advanceUntilIdle()

        vm.effect.test {
            vm.onIntent(CanBusIntent.SendTx)
            advanceUntilIdle()
            val eff = awaitItem()
            assertTrue(eff is CanBusEffect.ShowMessage)
            assertTrue((eff as CanBusEffect.ShowMessage).message.contains("disarmed"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `RequestExport emits LaunchExportFilePicker with expected filename`() = runTest {
        val vm = CanBusViewModel(bleDataSource, repository, TestDispatcherProvider(testDispatcher))
        advanceUntilIdle()

        vm.effect.test {
            vm.onIntent(CanBusIntent.RequestExport("abcdef12-3456", CanExportFormat.CANDUMP))
            val eff = awaitItem()
            assertTrue(eff is CanBusEffect.LaunchExportFilePicker)
            assertEquals("xcan_abcdef12.log", (eff as CanBusEffect.LaunchExportFilePicker).suggestedFileName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `DeleteSession supports 5s UndoDeleteSession and commits after timeout`() = runTest {
        val cap = CanSessionSummary(
            id = "cap-1",
            name = "Capture HS",
            busProfile = CanBusProfile.HS_CAN_11_500,
            startedAtMs = 1_000L,
            endedAtMs = 5_000L,
            frameCount = 420,
            uniqueIdCount = 12,
            gatewayStatus = GatewayStatus.UNKNOWN
        )
        every { repository.observeSessions() } returns MutableStateFlow(listOf(cap))

        val vm = CanBusViewModel(bleDataSource, repository, TestDispatcherProvider(testDispatcher))
        advanceUntilIdle()
        assertEquals(1, vm.state.value.savedSessions.size)

        vm.onIntent(CanBusIntent.DeleteSession("cap-1"))
        assertEquals(0, vm.state.value.savedSessions.size)
        assertEquals("cap-1", vm.state.value.pendingDeleteSessionId)

        vm.onIntent(CanBusIntent.UndoDeleteSession)
        assertEquals(1, vm.state.value.savedSessions.size)
        coVerify(exactly = 0) { repository.deleteSession(any()) }

        vm.onIntent(CanBusIntent.DeleteSession("cap-1"))
        advanceTimeBy(5_001L)
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.deleteSession("cap-1") }
    }
}
