package com.pavloglez.xcan.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pavloglez.xcan.core.database.entity.ServiceScheduleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ServiceScheduleDao {
    @Query("SELECT * FROM service_schedules WHERE carId = :carId ORDER BY intervalKm ASC")
    fun getSchedulesForCar(carId: String): Flow<List<ServiceScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertSchedule(schedule: ServiceScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertSchedules(schedules: List<ServiceScheduleEntity>)

    @Query("UPDATE service_schedules SET lastServiceMileage = :mileage, lastServiceDateMs = :dateMs WHERE id = :id")
    fun recordService(id: String, mileage: Int, dateMs: Long)

    @Query("DELETE FROM service_schedules WHERE id = :id")
    fun deleteSchedule(id: String)
}
