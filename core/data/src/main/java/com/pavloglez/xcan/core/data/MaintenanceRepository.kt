package com.pavloglez.xcan.core.data

import com.pavloglez.xcan.core.database.dao.MaintenanceDao
import com.pavloglez.xcan.core.database.dao.ServiceScheduleDao
import com.pavloglez.xcan.core.database.entity.toDomainModel
import com.pavloglez.xcan.core.database.entity.toEntity
import com.pavloglez.xcan.core.model.DispatcherProvider
import com.pavloglez.xcan.core.model.MaintenanceLog
import com.pavloglez.xcan.core.model.ServiceSchedule
import com.pavloglez.xcan.core.network.XCanApiService
import com.pavloglez.xcan.core.network.model.toDomainModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MaintenanceRepository @Inject constructor(
    private val dispatchers: DispatcherProvider,
    private val maintenanceDao: MaintenanceDao,
    private val serviceScheduleDao: ServiceScheduleDao,
    private val apiService: XCanApiService,
    private val carRepository: CarRepository
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getAllLogs(): Flow<List<MaintenanceLog>> {
        return carRepository.getActiveCar().flatMapLatest { car ->
            if (car == null) {
                emptyFlow()
            } else {
                maintenanceDao.getAllLogs(car.id).map { entities ->
                    entities.map { it.toDomainModel() }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getSchedules(): Flow<List<ServiceSchedule>> {
        return carRepository.getActiveCar().flatMapLatest { car ->
            if (car == null) {
                emptyFlow()
            } else {
                serviceScheduleDao.getSchedulesForCar(car.id).map { entities ->
                    if (entities.isEmpty()) {
                        val defaultSchedules = listOf(
                            ServiceSchedule(
                                id = "${car.id}_oil",
                                carId = car.id,
                                title = "Engine oil & filter",
                                intervalKm = 10000,
                                intervalMonths = 12,
                                lastServiceMileage = car.odometerKm,
                                lastServiceDateMs = System.currentTimeMillis()
                            ),
                            ServiceSchedule(
                                id = "${car.id}_air",
                                carId = car.id,
                                title = "Engine air filter",
                                intervalKm = 20000,
                                intervalMonths = null,
                                lastServiceMileage = null,
                                lastServiceDateMs = null
                            ),
                            ServiceSchedule(
                                id = "${car.id}_cabin",
                                carId = car.id,
                                title = "Cabin filter",
                                intervalKm = 20000,
                                intervalMonths = null,
                                lastServiceMileage = null,
                                lastServiceDateMs = null
                            ),
                            ServiceSchedule(
                                id = "${car.id}_plugs",
                                carId = car.id,
                                title = "Spark plugs",
                                intervalKm = 60000,
                                intervalMonths = null,
                                lastServiceMileage = null,
                                lastServiceDateMs = null
                            )
                        )
                        withContext(dispatchers.io) {
                            serviceScheduleDao.insertSchedules(defaultSchedules.map { it.toEntity() })
                        }
                        defaultSchedules
                    } else {
                        entities.map { it.toDomainModel() }
                    }
                }
            }
        }
    }

    suspend fun addLog(log: MaintenanceLog) {
        withContext(dispatchers.io) {
            maintenanceDao.insertLog(log.toEntity())
        }
    }

    suspend fun addSchedule(schedule: ServiceSchedule) {
        withContext(dispatchers.io) {
            serviceScheduleDao.insertSchedule(schedule.toEntity())
        }
    }

    suspend fun recordServiceCompleted(scheduleId: String, mileage: Int, dateMs: Long) {
        withContext(dispatchers.io) {
            serviceScheduleDao.recordService(scheduleId, mileage, dateMs)
        }
    }

    suspend fun syncLogs() {
        withContext(dispatchers.io) {
            try {
                val remoteLogs = apiService.fetchMaintenanceLogs()
                maintenanceDao.insertLogs(remoteLogs.map { it.toDomainModel().toEntity() })
            } catch (e: Exception) {
                // Ignore network errors, rely on local cache
            }
        }
    }
}
