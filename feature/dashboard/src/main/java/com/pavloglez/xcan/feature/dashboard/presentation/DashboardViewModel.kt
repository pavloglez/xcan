package com.pavloglez.xcan.feature.dashboard.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.data.CarRepository
import com.pavloglez.xcan.core.data.UserPreferencesRepository
import com.pavloglez.xcan.core.model.GearEstimator
import com.pavloglez.xcan.core.model.GeoFix
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.model.LocationTelemetrySource
import com.pavloglez.xcan.core.model.MotionReading
import com.pavloglez.xcan.core.model.MotionSensorSource
import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.model.SensorRepository
import com.pavloglez.xcan.core.model.SensorScanStatus
import com.pavloglez.xcan.core.model.TelemetryFrame
import com.pavloglez.xcan.core.model.TrackSessionState
import com.pavloglez.xcan.core.model.TrackSessionTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardState(
    val telemetry: TelemetryFrame? = null,
    val useMetric: Boolean = false,
    val supportedSensors: List<ObdSensor> = emptyList(),
    val sensorScanStatus: SensorScanStatus = SensorScanStatus.IDLE,
    val selectedSensors: Set<String> = emptySet(),
    val allKnownSensors: List<ObdSensor> = emptyList(),
    val isTrackMode: Boolean = false,
    val isFrozen: Boolean = false,
    val linkMetrics: LinkMetrics = LinkMetrics(),
    val sessionPeaks: Map<String, Float> = emptyMap(),
    val sessionMins: Map<String, Float> = emptyMap(),
    val mafTraceSamples: List<Float> = emptyList(),
    val geoFix: GeoFix? = null,
    val motion: MotionReading? = null,
    val estimatedGear: String = "--",
    val trackSession: TrackSessionState = TrackSessionState(),
    val isVirtualSession: Boolean = false
)

sealed interface DashboardEffect {
    data class ShowToast(val message: String) : DashboardEffect
}

private data class LocalTelemetryOverlay(
    val isTrackMode: Boolean = false,
    val frozenFrame: TelemetryFrame? = null,
    val peaks: Map<String, Float> = emptyMap(),
    val mins: Map<String, Float> = emptyMap(),
    val traceSamples: List<Float> = emptyList(),
    val geoFix: GeoFix? = null,
    val motion: MotionReading? = null,
    val trackSession: TrackSessionState = TrackSessionState()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val bleDataSource: BleDataSource,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val sensorRepository: SensorRepository,
    private val carRepository: CarRepository,
    private val locationTelemetrySource: LocationTelemetrySource,
    private val motionSensorSource: MotionSensorSource
) : ViewModel() {

    constructor(
        bleDataSource: BleDataSource,
        userPreferencesRepository: UserPreferencesRepository,
        sensorRepository: SensorRepository,
        carRepository: CarRepository
    ) : this(
        bleDataSource = bleDataSource,
        userPreferencesRepository = userPreferencesRepository,
        sensorRepository = sensorRepository,
        carRepository = carRepository,
        locationTelemetrySource = object : LocationTelemetrySource {
            override fun observeLocations(): Flow<GeoFix?> = flowOf(null)
        },
        motionSensorSource = object : MotionSensorSource {
            override fun observeMotion(): Flow<MotionReading?> = flowOf(null)
        }
    )

    private val _effect = Channel<DashboardEffect>()
    val effect: Flow<DashboardEffect> = _effect.receiveAsFlow()

    private val _supportedSensors = MutableStateFlow<List<ObdSensor>>(emptyList())
    private val _overlay = MutableStateFlow(LocalTelemetryOverlay())
    private val _locationEnabled = MutableStateFlow(true)
    private var wasVirtualConnected: Boolean = false

    private val virtualSessionFlow: Flow<Boolean> = runCatching { bleDataSource.isVirtualSession }
        .getOrElse { flowOf(false) }
        .onStart { emit(false) }
        .distinctUntilChanged()

    private fun isVirtualActive(): Boolean =
        runCatching { bleDataSource.isVirtualSession.value }.getOrDefault(false)

    private val activeCarSelectedSensors = carRepository.getActiveCar()
        .flatMapLatest { car ->
            userPreferencesRepository.getSelectedSensors(car?.id)
        }

    init {
        viewModelScope.launch {
            combine(activeCarSelectedSensors, _overlay) { pids, overlay ->
                if (overlay.isTrackMode) {
                    (pids + ObdConstants.TRACK_MODE_PIDS).toList()
                } else if (pids.isEmpty()) {
                    ObdConstants.BENTO_DASHBOARD_PIDS.toList()
                } else {
                    (pids + ObdConstants.BENTO_DASHBOARD_PIDS).toList()
                }
            }.collect { pollingList ->
                bleDataSource.setPollingPids(pollingList)
            }
        }

        viewModelScope.launch {
            bleDataSource.connectionState.collect { status ->
                if (status == ConnectionStatus.CONNECTED) {
                    wasVirtualConnected = isVirtualActive()
                    scanSensors(forceRescan = false)
                } else if (status == ConnectionStatus.DISCONNECTED && wasVirtualConnected) {
                    wasVirtualConnected = false
                    _supportedSensors.value = emptyList()
                }
            }
        }

        viewModelScope.launch {
            bleDataSource.telemetry.collect { frame ->
                if (frame.sensors.isEmpty()) return@collect
                val current = _overlay.value
                val newPeaks = current.peaks.toMutableMap()
                val newMins = current.mins.toMutableMap()
                for ((pid, v) in frame.sensors) {
                    newPeaks[pid] = maxOf(newPeaks[pid] ?: v, v)
                    newMins[pid] = minOf(newMins[pid] ?: v, v)
                }

                val traceValue = frame.sensors[ObdConstants.PID_MAF_FLOW]
                    ?: frame.sensors[ObdConstants.PID_ENGINE_LOAD]
                val nextTrace = if (traceValue != null && current.frozenFrame == null) {
                    (current.traceSamples + traceValue).takeLast(MAX_TRACE_SAMPLES)
                } else {
                    current.traceSamples
                }

                val speedKmh = frame.sensors[ObdConstants.PID_VEHICLE_SPEED]
                    ?: current.geoFix?.speedKmh
                val rpm = frame.sensors[ObdConstants.PID_ENGINE_RPM]
                val updatedTrack = TrackSessionTracker.onTelemetry(
                    state = current.trackSession,
                    speedKmh = speedKmh,
                    rpm = rpm,
                    geoFix = current.geoFix,
                    nowMs = frame.timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                )

                _overlay.value = current.copy(
                    peaks = newPeaks,
                    mins = newMins,
                    traceSamples = nextTrace,
                    trackSession = updatedTrack
                )
            }
        }

        viewModelScope.launch {
            _locationEnabled.flatMapLatest { enabled ->
                if (enabled) locationTelemetrySource.observeLocations() else flowOf(null)
            }.collect { fix ->
                val current = _overlay.value
                val updatedTrack = if (fix != null) {
                    TrackSessionTracker.onTelemetry(
                        state = current.trackSession,
                        speedKmh = fix.speedKmh,
                        rpm = null,
                        geoFix = fix,
                        nowMs = fix.timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                } else {
                    current.trackSession
                }
                _overlay.value = current.copy(geoFix = fix, trackSession = updatedTrack)
            }
        }

        viewModelScope.launch {
            motionSensorSource.observeMotion().collect { reading ->
                _overlay.value = _overlay.value.copy(motion = reading)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    val state: StateFlow<DashboardState> = combine(
        bleDataSource.telemetry,
        userPreferencesRepository.useMetric,
        _supportedSensors,
        bleDataSource.sensorScanStatus,
        activeCarSelectedSensors,
        sensorRepository.getSensors(),
        bleDataSource.linkMetrics,
        _overlay,
        virtualSessionFlow
    ) { args ->
        val liveFrame = args[0] as? TelemetryFrame
        val useMetric = args[1] as Boolean
        val supported = args[2] as List<ObdSensor>
        val scanStatus = args[3] as SensorScanStatus
        val selected = args[4] as Set<String>
        val allKnown = args[5] as List<ObdSensor>
        val linkMetrics = (args[6] as? LinkMetrics) ?: LinkMetrics()
        val overlay = args[7] as LocalTelemetryOverlay
        val isVirtual = (args[8] as? Boolean) ?: false

        val displayFrame = overlay.frozenFrame ?: liveFrame
        val speedKmh = displayFrame?.sensors?.get(ObdConstants.PID_VEHICLE_SPEED)
            ?: overlay.geoFix?.speedKmh
        val rpm = displayFrame?.sensors?.get(ObdConstants.PID_ENGINE_RPM)
        val actualGear = displayFrame?.sensors?.get(ObdConstants.PID_ACTUAL_GEAR)
        val gear = GearEstimator.estimateGear(actualGear, speedKmh, rpm)

        DashboardState(
            telemetry = displayFrame,
            useMetric = useMetric,
            supportedSensors = supported,
            sensorScanStatus = scanStatus,
            selectedSensors = selected,
            allKnownSensors = allKnown,
            isTrackMode = overlay.isTrackMode,
            isFrozen = overlay.frozenFrame != null,
            linkMetrics = linkMetrics,
            sessionPeaks = overlay.peaks,
            sessionMins = overlay.mins,
            mafTraceSamples = overlay.traceSamples,
            geoFix = overlay.geoFix,
            motion = overlay.motion,
            estimatedGear = gear,
            trackSession = overlay.trackSession,
            isVirtualSession = isVirtual
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(ObdConstants.STOP_TIMEOUT_MS), DashboardState())

    fun setSelectedSensors(sensors: Set<String>) {
        viewModelScope.launch {
            val carId = carRepository.getActiveCar().firstOrNull()?.id
            userPreferencesRepository.setSelectedSensors(carId, sensors)
        }
    }

    fun scanSensors(forceRescan: Boolean = false) {
        viewModelScope.launch {
            val isVirtual = isVirtualActive()
            val activeCar = carRepository.getActiveCar().firstOrNull()
            if (!forceRescan && !isVirtual) {
                val cachedPids = userPreferencesRepository.getSupportedPids(activeCar?.id).firstOrNull()
                if (!cachedPids.isNullOrEmpty()) {
                    val allKnown = sensorRepository.getSensors().firstOrNull() ?: emptyList()
                    _supportedSensors.value = allKnown.filter { cachedPids.contains(it.pid) }
                    return@launch
                }
            }

            val discovered = bleDataSource.getSupportedSensors()
            _supportedSensors.value = discovered
            if (discovered.isNotEmpty() && !isVirtual) {
                val pidSet = discovered.map { it.pid }.toSet()
                userPreferencesRepository.setSupportedPids(activeCar?.id, pidSet)
            }
        }
    }

    fun toggleTrackMode() {
        val current = _overlay.value
        val nextTrackMode = !current.isTrackMode
        val nextSession = if (nextTrackMode && !current.trackSession.isActive) {
            TrackSessionTracker.start(System.currentTimeMillis())
        } else {
            current.trackSession
        }
        _overlay.value = current.copy(isTrackMode = nextTrackMode, trackSession = nextSession)
    }

    fun toggleFreezeFrame() {
        val current = _overlay.value
        val nextFrozen = if (current.frozenFrame != null) {
            null
        } else {
            state.value.telemetry ?: TelemetryFrame("freeze", System.currentTimeMillis(), emptyMap())
        }
        _overlay.value = current.copy(frozenFrame = nextFrozen)
    }

    fun markLap() {
        val current = _overlay.value
        val updated = TrackSessionTracker.markLap(
            state = current.trackSession,
            geoFix = current.geoFix,
            nowMs = System.currentTimeMillis()
        )
        _overlay.value = current.copy(trackSession = updated)
    }

    fun pitIn() {
        val current = _overlay.value
        val stopped = TrackSessionTracker.stop(current.trackSession)
        _overlay.value = current.copy(isTrackMode = false, trackSession = stopped)
    }

    fun resetPeaks() {
        _overlay.value = _overlay.value.copy(peaks = emptyMap(), mins = emptyMap())
    }

    fun refreshLocationSubscription() {
        _locationEnabled.value = false
        _locationEnabled.value = true
    }

    companion object {
        private const val MAX_TRACE_SAMPLES = 60
    }
}
