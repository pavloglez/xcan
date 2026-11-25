package com.pavloglez.xcan.feature.maintenance

import app.cash.turbine.test
import com.pavloglez.xcan.core.data.CarRepository
import com.pavloglez.xcan.core.data.MaintenanceRepository
import com.pavloglez.xcan.core.data.UserPreferencesRepository
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.MaintenanceLog
import com.pavloglez.xcan.core.model.ServiceSchedule
import com.pavloglez.xcan.feature.maintenance.presentation.MaintenanceIntent
import com.pavloglez.xcan.feature.maintenance.presentation.MaintenanceViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MaintenanceViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var maintenanceRepository: MaintenanceRepository
    private lateinit var carRepository: CarRepository
    private lateinit var userPreferencesRepository: UserPreferencesRepository
    private lateinit var viewModel: MaintenanceViewModel

    private val activeCarFlow = MutableStateFlow<CarProfile?>(
        CarProfile("1", "Demo car", "Honda", "Civic", 2022, true, odometerKm = 192015)
    )
    private val schedulesFlow = MutableStateFlow<List<ServiceSchedule>>(
        listOf(
            ServiceSchedule("s1", "1", "Engine oil & filter", 10000, 12, 192015, System.currentTimeMillis())
        )
    )
    private val logsFlow = MutableStateFlow<List<MaintenanceLog>>(emptyList())
    private val useMetricFlow = MutableStateFlow(true)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        maintenanceRepository = mockk(relaxed = true)
        carRepository = mockk(relaxed = true)
        userPreferencesRepository = mockk(relaxed = true)

        every { maintenanceRepository.getAllLogs() } returns logsFlow
        every { maintenanceRepository.getSchedules() } returns schedulesFlow
        every { carRepository.getActiveCar() } returns activeCarFlow
        every { userPreferencesRepository.useMetric } returns useMetricFlow

        viewModel = MaintenanceViewModel(maintenanceRepository, carRepository, userPreferencesRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state loads active car schedules and odometer`() = runTest(testDispatcher) {
        viewModel.state.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()

            val loaded = expectMostRecentItem()
            assertEquals("Demo car", loaded.activeCar?.name)
            assertEquals(192015, loaded.odometerReading)
            assertEquals(1, loaded.schedules.size)
            assertEquals("Engine oil & filter", loaded.schedules.first().title)
            assertTrue(loaded.useMetric)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `update odometer intent triggers repository`() = runTest(testDispatcher) {
        coEvery { carRepository.updateOdometer(any(), any()) } returns Unit

        viewModel.state.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onIntent(MaintenanceIntent.UpdateOdometer(195000))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify { carRepository.updateOdometer("1", 195000) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `record service completed triggers repository updates`() = runTest(testDispatcher) {
        coEvery { maintenanceRepository.recordServiceCompleted(any(), any(), any()) } returns Unit
        coEvery { maintenanceRepository.addLog(any()) } returns Unit

        viewModel.state.test {
            awaitItem()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onIntent(MaintenanceIntent.RecordServiceCompleted("s1", "Engine oil & filter", 192015))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify { maintenanceRepository.recordServiceCompleted("s1", 192015, any()) }
            coVerify { maintenanceRepository.addLog(match { it.serviceType == "Engine oil & filter" }) }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
