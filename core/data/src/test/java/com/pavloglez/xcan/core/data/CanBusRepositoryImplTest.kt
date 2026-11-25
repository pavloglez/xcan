package com.pavloglez.xcan.core.data

import com.pavloglez.xcan.core.bluetooth.CanBusDataSource
import com.pavloglez.xcan.core.data.repository.CanBusRepositoryImpl
import com.pavloglez.xcan.core.database.dao.CanBusDao
import com.pavloglez.xcan.core.database.entity.CanFrameEntity
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.CanFrame
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.model.TxAuditRecord
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class CanBusRepositoryImplTest {

    private class TestDispatcherProvider(private val dispatcher: TestDispatcher) : DispatcherProvider {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
    }

    @Test
    fun `records batched CAN frames and streams candump and CSV exports`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val framesFlow = MutableSharedFlow<CanFrame>(extraBufferCapacity = 16)
        val auditFlow = MutableSharedFlow<TxAuditRecord>(extraBufferCapacity = 16)

        val dataSource = mockk<CanBusDataSource>(relaxed = true)
        every { dataSource.frames } returns framesFlow
        every { dataSource.txAuditEvents } returns auditFlow
        every { dataSource.gatewayStatus } returns MutableStateFlow(GatewayStatus.OPEN_BUS)

        val storedFrames = mutableListOf<CanFrameEntity>()
        val dao = mockk<CanBusDao>(relaxed = true)
        every { dao.insertFrames(any()) } answers {
            storedFrames.addAll(firstArg<List<CanFrameEntity>>())
            emptyList()
        }
        every { dao.getFramesPage(any(), any(), any()) } answers {
            val offset = thirdArg<Int>()
            val limit = secondArg<Int>()
            if (offset >= storedFrames.size) emptyList()
            else storedFrames.subList(offset, minOf(offset + limit, storedFrames.size))
        }

        val repo = CanBusRepositoryImpl(dataSource, dao, TestDispatcherProvider(dispatcher))
        runCurrent()

        val sessionId = repo.startRecording("Track Test", CanBusProfile.HS_CAN_11_500)
        runCurrent()

        framesFlow.emit(CanFrame(1_000_000L, 0x7E8, false, listOf(0x06, 0x41, 0x00, 0xBE).map { it.toByte() }))
        framesFlow.emit(CanFrame(1_500_000L, 0x120, false, listOf(0xAA, 0xBB).map { it.toByte() }))
        runCurrent()

        repo.stopRecording()
        runCurrent()

        assertEquals(2, storedFrames.size)

        val candumpOut = ByteArrayOutputStream()
        val countCandump = repo.exportSession(sessionId, CanExportFormat.CANDUMP, candumpOut)
        assertEquals(2L, countCandump)
        val candumpText = candumpOut.toString(Charsets.UTF_8.name())
        assertTrue(candumpText.contains("(1.000000) can0 7E8#064100BE"))
        assertTrue(candumpText.contains("(1.500000) can0 120#AABB"))

        val csvOut = ByteArrayOutputStream()
        val countCsv = repo.exportSession(sessionId, CanExportFormat.CSV, csvOut)
        assertEquals(2L, countCsv)
        val csvText = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvText.startsWith("timestamp_us,can_id,extended,dlc,data_hex"))
        assertTrue(csvText.contains("1000000,7E8,false,4,06 41 00 BE"))

        // Also verify TX audit auto-persistence
        auditFlow.emit(
            TxAuditRecord(
                timestampMs = 5_000L,
                targetId = 0x7E0,
                isExtended = false,
                serviceId = 0x3E,
                payloadHex = "00",
                allowed = true,
                denialReason = null,
                responseSummary = "Positive"
            )
        )
        runCurrent()
        verify(exactly = 1) { dao.insertTxAudit(any()) }
    }
}
