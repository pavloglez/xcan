package com.pavloglez.xcan.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pavloglez.xcan.core.model.ServiceSchedule

@Entity(tableName = "service_schedules")
data class ServiceScheduleEntity(
    @PrimaryKey
    val id: String,
    val carId: String,
    val title: String,
    val intervalKm: Int,
    val intervalMonths: Int? = null,
    val lastServiceMileage: Int? = null,
    val lastServiceDateMs: Long? = null
)

fun ServiceScheduleEntity.toDomainModel(): ServiceSchedule = ServiceSchedule(
    id = id,
    carId = carId,
    title = title,
    intervalKm = intervalKm,
    intervalMonths = intervalMonths,
    lastServiceMileage = lastServiceMileage,
    lastServiceDateMs = lastServiceDateMs
)

fun ServiceSchedule.toEntity(): ServiceScheduleEntity = ServiceScheduleEntity(
    id = id,
    carId = carId,
    title = title,
    intervalKm = intervalKm,
    intervalMonths = intervalMonths,
    lastServiceMileage = lastServiceMileage,
    lastServiceDateMs = lastServiceDateMs
)
