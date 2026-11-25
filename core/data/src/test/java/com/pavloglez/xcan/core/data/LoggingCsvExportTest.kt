package com.pavloglez.xcan.core.data

import com.pavloglez.xcan.core.database.dao.LogEntryDao
import com.pavloglez.xcan.core.database.dao.LogSessionDao
import com.pavloglez.xcan.core.database.entity.LogEntryEntity
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.ObdSensor
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class LoggingCsvExportTest {

    @Test
    fun `exportSessionCsv formats header, elapsed time, and sensor metadata`() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = testDispatcher
            override val io: CoroutineDispatcher = testDispatcher
            override val default: CoroutineDispatcher = testDispatcher
        }
        val sessionDao = mockk<LogSessionDao>(relaxed = true)
        val entryDao = mockk<LogEntryDao>()
        every { entryDao.getEntriesForSession("sess-1") } returns flowOf(
            listOf(
                LogEntryEntity(id = 1, sessionId = "sess-1", timestampMs = 1_000L, pid = "010C", value = 1840.4f),
                LogEntryEntity(id = 2, sessionId = "sess-1", timestampMs = 1_500L, pid = "0105", value = 88.0f)
            )
        )

        val repo = LoggingRepository(dispatchers, sessionDao, entryDao)
        val sensors = mapOf(
            "010C" to ObdSensor(pid = "010C", displayName = "Engine RPM", unit = "RPM", expectedBytes = 2, formula = "(A*256+B)/4"),
            "0105" to ObdSensor(pid = "0105", displayName = "Coolant Temp", unit = "°C", expectedBytes = 1, formula = "A-40")
        )
        val out = ByteArrayOutputStream()
        val count = repo.exportSessionCsv("sess-1", sensors, out)

        assertEquals(2L, count)
        val lines = out.toString(Charsets.UTF_8.name()).trim().lines()
        assertEquals(LoggingRepository.CSV_HEADER, lines[0])
        assertTrue(lines[1].contains("1000,0.000,010C,Engine RPM,1840.4000,RPM"))
        assertTrue(lines[2].contains("1500,0.500,0105,Coolant Temp,88.0000,°C"))
    }
}
