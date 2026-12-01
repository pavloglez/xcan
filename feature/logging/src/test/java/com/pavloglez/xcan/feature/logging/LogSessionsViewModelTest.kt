package com.pavloglez.xcan.feature.logging

import app.cash.turbine.test
import com.pavloglez.xcan.core.data.LoggingRepository
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.LogSession
import com.pavloglez.xcan.feature.logging.presentation.LogSessionsIntent
import com.pavloglez.xcan.feature.logging.presentation.LogSessionsViewModel
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogSessionsViewModelTest {

    private lateinit var testDispatcher: TestDispatcher
    private lateinit var repository: LoggingRepository
    private lateinit var sessionsFlow: MutableStateFlow<List<LogSession>>

    private class TestDispatchers(private val d: TestDispatcher) : DispatcherProvider {
        override val main: CoroutineDispatcher = d
        override val io: CoroutineDispatcher = d
        override val default: CoroutineDispatcher = d
    }

    private val session1 = LogSession(
        id = "s1",
        carId = "c1",
        carLabel = "2018 Mazda 3",
        startTimeMs = 1_000L,
        endTimeMs = 9_000L
    )
    private val session2 = LogSession(
        id = "s2",
        carId = "c1",
        carLabel = "2020 Civic Type R",
        startTimeMs = 10_000L,
        endTimeMs = 20_000L
    )

    @Before
    fun setup() {
        testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        sessionsFlow = MutableStateFlow(listOf(session1, session2))
        repository = mockk(relaxed = true)
        every { repository.getAllSessions() } returns sessionsFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `DeleteSession hides session immediately and UndoDeleteSession restores without repository call`() = runTest(testDispatcher) {
        val vm = LogSessionsViewModel(repository, TestDispatchers(testDispatcher))

        vm.state.test {
            awaitItem() // initial
            runCurrent()
            val loaded = awaitItem()
            assertEquals(2, loaded.sessions.size)

            vm.onIntent(LogSessionsIntent.DeleteSession(session1))
            runCurrent()
            val hidden = awaitItem()
            assertEquals(listOf(session2), hidden.sessions)
            assertEquals(session1, hidden.pendingDeleteSession)

            vm.onIntent(LogSessionsIntent.UndoDeleteSession)
            runCurrent()
            val restored = awaitItem()
            assertEquals(listOf(session1, session2), restored.sessions)
            assertNull(restored.pendingDeleteSession)

            advanceTimeBy(6_000L)
            runCurrent()
            coVerify(exactly = 0) { repository.deleteSession(any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `DeleteSession commits repository delete after 5 second undo window`() = runTest(testDispatcher) {
        val vm = LogSessionsViewModel(repository, TestDispatchers(testDispatcher))

        vm.state.test {
            awaitItem()
            runCurrent()
            awaitItem()

            vm.onIntent(LogSessionsIntent.DeleteSession(session1))
            runCurrent()
            val pending = awaitItem()
            assertEquals(session1, pending.pendingDeleteSession)

            advanceTimeBy(5_001L)
            runCurrent()
            awaitItem()

            coVerify(exactly = 1) { repository.deleteSession(session1) }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
