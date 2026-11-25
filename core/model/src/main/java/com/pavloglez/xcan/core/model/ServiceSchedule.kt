package com.pavloglez.xcan.core.model

data class ServiceSchedule(
    val id: String,
    val carId: String,
    val title: String,
    val intervalKm: Int,
    val intervalMonths: Int? = null,
    val lastServiceMileage: Int? = null,
    val lastServiceDateMs: Long? = null
) {
    fun calculateProgress(currentMileage: Int, currentTimeMs: Long = System.currentTimeMillis()): ScheduleProgress {
        val lastMileage = lastServiceMileage
        if (lastMileage == null) {
            return ScheduleProgress(
                remainingKm = intervalKm,
                remainingMonths = intervalMonths,
                progressFraction = 0f,
                isRecorded = false
            )
        }

        val nextDueMileage = lastMileage + intervalKm
        val remainingKm = (nextDueMileage - currentMileage).coerceAtLeast(0)
        val distanceDriven = (currentMileage - lastMileage).coerceAtLeast(0)
        val distanceFraction = 1f - (distanceDriven.toFloat() / intervalKm.toFloat()).coerceIn(0f, 1f)

        val remainingMonths = if (intervalMonths != null && lastServiceDateMs != null) {
            val elapsedMs = (currentTimeMs - lastServiceDateMs).coerceAtLeast(0)
            val elapsedMonths = (elapsedMs / (1000L * 60 * 60 * 24 * 30)).toInt()
            (intervalMonths - elapsedMonths).coerceAtLeast(0)
        } else {
            intervalMonths
        }

        return ScheduleProgress(
            remainingKm = remainingKm,
            remainingMonths = remainingMonths,
            progressFraction = distanceFraction,
            isRecorded = true
        )
    }
}

data class ScheduleProgress(
    val remainingKm: Int,
    val remainingMonths: Int?,
    val progressFraction: Float,
    val isRecorded: Boolean
)
