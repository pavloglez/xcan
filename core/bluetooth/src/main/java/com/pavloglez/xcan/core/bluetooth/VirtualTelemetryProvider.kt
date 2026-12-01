package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.model.GeoFix
import com.pavloglez.xcan.core.model.MotionReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Streams synthetic closed-circuit GPS fixes and G-force motion readings
 * synchronized with the active virtual vehicle driving loop.
 */
interface VirtualTelemetryProvider {
    val isActive: StateFlow<Boolean>
    fun observeGeoFixes(): Flow<GeoFix>
    fun observeMotionReadings(): Flow<MotionReading>
}
