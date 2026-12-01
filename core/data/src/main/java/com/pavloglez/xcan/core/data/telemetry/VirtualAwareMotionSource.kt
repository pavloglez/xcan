package com.pavloglez.xcan.core.data.telemetry

import com.pavloglez.xcan.core.bluetooth.VirtualTelemetryProvider
import com.pavloglez.xcan.core.model.MotionReading
import com.pavloglez.xcan.core.model.MotionSensorSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class VirtualAwareMotionSource @Inject constructor(
    private val androidMotionSource: AndroidMotionSource,
    private val virtualTelemetryProvider: VirtualTelemetryProvider
) : MotionSensorSource {

    override fun observeMotion(): Flow<MotionReading?> =
        virtualTelemetryProvider.isActive.flatMapLatest { isVirtual ->
            if (isVirtual) {
                virtualTelemetryProvider.observeMotionReadings()
            } else {
                androidMotionSource.observeMotion()
            }
        }
}
