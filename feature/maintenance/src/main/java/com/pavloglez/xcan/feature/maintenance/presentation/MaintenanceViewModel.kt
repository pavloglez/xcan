package com.pavloglez.xcan.feature.maintenance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.data.CarRepository
import com.pavloglez.xcan.core.data.MaintenanceRepository
import com.pavloglez.xcan.core.data.UserPreferencesRepository
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.MaintenanceLog
import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.ServiceSchedule
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class MaintenanceState(
    val logs: List<MaintenanceLog> = emptyList(),
    val schedules: List<ServiceSchedule> = emptyList(),
    val isLoading: Boolean = true,
    val activeCar: CarProfile? = null,
    val useMetric: Boolean = false,
    val isReadingOdometer: Boolean = false,
    val promptManualOdometer: Boolean = false
) {
    val odometerReading: Int get() = activeCar?.odometerKm ?: 192015
}

sealed interface MaintenanceIntent {
    data class AddLog(val serviceType: String, val notes: String, val mileage: Int, val relatedDtc: String?) : MaintenanceIntent
    data class UpdateOdometer(val newMileage: Int) : MaintenanceIntent
    data object ReadOdometerFromCar : MaintenanceIntent
    data object DismissManualOdometerPrompt : MaintenanceIntent
    data class RecordServiceCompleted(val scheduleId: String, val title: String, val mileage: Int) : MaintenanceIntent
    data class AddSchedule(val title: String, val intervalKm: Int, val intervalMonths: Int?) : MaintenanceIntent
}

private data class OdometerControls(val isReading: Boolean, val promptManual: Boolean)

@HiltViewModel
class MaintenanceViewModel @Inject constructor(
    private val maintenanceRepository: MaintenanceRepository,
    private val carRepository: CarRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val bleDataSource: BleDataSource?
) : ViewModel() {

    constructor(
        maintenanceRepository: MaintenanceRepository,
        carRepository: CarRepository,
        userPreferencesRepository: UserPreferencesRepository
    ) : this(
        maintenanceRepository = maintenanceRepository,
        carRepository = carRepository,
        userPreferencesRepository = userPreferencesRepository,
        bleDataSource = null
    )

    private val _isReadingOdometer = MutableStateFlow(false)
    private val _promptManualOdometer = MutableStateFlow(false)

    private val odometerControls = combine(_isReadingOdometer, _promptManualOdometer) { isReading, promptManual ->
        OdometerControls(isReading, promptManual)
    }

    val state: StateFlow<MaintenanceState> = combine(
        maintenanceRepository.getAllLogs(),
        maintenanceRepository.getSchedules(),
        carRepository.getActiveCar(),
        userPreferencesRepository.useMetric,
        odometerControls
    ) { logs, schedules, activeCar, useMetric, odoControls ->
        MaintenanceState(
            logs = logs,
            schedules = schedules,
            isLoading = false,
            activeCar = activeCar,
            useMetric = useMetric,
            isReadingOdometer = odoControls.isReading,
            promptManualOdometer = odoControls.promptManual
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(ObdConstants.STOP_TIMEOUT_MS),
        initialValue = MaintenanceState(isLoading = true)
    )

    fun onIntent(intent: MaintenanceIntent) {
        when (intent) {
            is MaintenanceIntent.AddLog -> {
                viewModelScope.launch {
                    val currentCar = state.value.activeCar ?: return@launch
                    val newLog = MaintenanceLog(
                        id = UUID.randomUUID().toString(),
                        carId = currentCar.id,
                        serviceType = intent.serviceType,
                        dateMs = System.currentTimeMillis(),
                        mileage = intent.mileage,
                        cost = 0.0,
                        notes = intent.notes,
                        relatedDtc = intent.relatedDtc
                    )
                    maintenanceRepository.addLog(newLog)
                }
            }
            is MaintenanceIntent.UpdateOdometer -> {
                viewModelScope.launch {
                    val currentCar = state.value.activeCar ?: return@launch
                    carRepository.updateOdometer(currentCar.id, intent.newMileage)
                    _promptManualOdometer.value = false
                }
            }
            MaintenanceIntent.ReadOdometerFromCar -> {
                viewModelScope.launch {
                    _isReadingOdometer.value = true
                    val ecuOdometerKm = bleDataSource?.querySinglePid(ObdConstants.PID_ODOMETER)
                    _isReadingOdometer.value = false
                    val currentCar = state.value.activeCar
                    val isVirtual = bleDataSource?.isVirtualSession?.value == true
                    if (ecuOdometerKm != null && ecuOdometerKm > 0f && currentCar != null) {
                        // Skip database update in virtual mode (preserve real user data)
                        if (!isVirtual) {
                            carRepository.updateOdometer(currentCar.id, ecuOdometerKm.toInt())
                        }
                    } else {
                        _promptManualOdometer.value = true
                    }
                }
            }
            MaintenanceIntent.DismissManualOdometerPrompt -> {
                _promptManualOdometer.value = false
            }
            is MaintenanceIntent.RecordServiceCompleted -> {
                viewModelScope.launch {
                    val currentCar = state.value.activeCar ?: return@launch
                    maintenanceRepository.recordServiceCompleted(
                        scheduleId = intent.scheduleId,
                        mileage = intent.mileage,
                        dateMs = System.currentTimeMillis()
                    )
                    maintenanceRepository.addLog(
                        MaintenanceLog(
                            id = UUID.randomUUID().toString(),
                            carId = currentCar.id,
                            serviceType = intent.title,
                            dateMs = System.currentTimeMillis(),
                            mileage = intent.mileage,
                            cost = 0.0,
                            notes = "Scheduled service completed",
                            relatedDtc = null
                        )
                    )
                }
            }
            is MaintenanceIntent.AddSchedule -> {
                viewModelScope.launch {
                    val currentCar = state.value.activeCar ?: return@launch
                    val newSchedule = ServiceSchedule(
                        id = UUID.randomUUID().toString(),
                        carId = currentCar.id,
                        title = intent.title,
                        intervalKm = intent.intervalKm,
                        intervalMonths = intent.intervalMonths,
                        lastServiceMileage = currentCar.odometerKm,
                        lastServiceDateMs = System.currentTimeMillis()
                    )
                    maintenanceRepository.addSchedule(newSchedule)
                }
            }
        }
    }
}
