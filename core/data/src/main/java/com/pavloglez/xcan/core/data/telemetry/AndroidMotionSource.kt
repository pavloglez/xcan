package com.pavloglez.xcan.core.data.telemetry

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.pavloglez.xcan.core.model.MotionReading
import com.pavloglez.xcan.core.model.MotionSensorSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

@Singleton
class AndroidMotionSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) : MotionSensorSource {

    override fun observeMotion(): Flow<MotionReading?> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        if (sensorManager == null || sensor == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        var lastEmitMs = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastEmitMs < EMIT_THROTTLE_MS) return
                lastEmitMs = nowMs

                val latG = event.values.getOrElse(0) { 0f } / STANDARD_GRAVITY
                val lonG = event.values.getOrElse(2) { 0f } / STANDARD_GRAVITY
                val combG = sqrt((latG * latG) + (lonG * lonG))
                trySend(MotionReading(lateralG = latG, longitudinalG = lonG, combinedG = combG))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = runCatching {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }.getOrDefault(false)

        if (!registered) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        awaitClose {
            runCatching { sensorManager.unregisterListener(listener) }
        }
    }

    companion object {
        private const val STANDARD_GRAVITY = 9.80665f
        private const val EMIT_THROTTLE_MS = 80L
    }
}
