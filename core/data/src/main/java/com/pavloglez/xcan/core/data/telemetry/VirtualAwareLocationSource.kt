package com.pavloglez.xcan.core.data.telemetry

import com.pavloglez.xcan.core.bluetooth.VirtualTelemetryProvider
import com.pavloglez.xcan.core.model.GeoFix
import com.pavloglez.xcan.core.model.LocationTelemetrySource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class VirtualAwareLocationSource @Inject constructor(
    private val androidLocationSource: AndroidLocationSource,
    private val virtualTelemetryProvider: VirtualTelemetryProvider
) : LocationTelemetrySource {

    override fun observeLocations(): Flow<GeoFix?> =
        virtualTelemetryProvider.isActive.flatMapLatest { isVirtual ->
            if (isVirtual) {
                virtualTelemetryProvider.observeGeoFixes()
            } else {
                androidLocationSource.observeLocations()
            }
        }
}
