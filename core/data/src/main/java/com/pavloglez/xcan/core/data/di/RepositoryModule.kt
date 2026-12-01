package com.pavloglez.xcan.core.data.di

import com.pavloglez.xcan.core.data.CanBusRepository
import com.pavloglez.xcan.core.data.repository.CanBusRepositoryImpl
import com.pavloglez.xcan.core.data.repository.SensorRepositoryImpl
import com.pavloglez.xcan.core.data.telemetry.VirtualAwareLocationSource
import com.pavloglez.xcan.core.data.telemetry.VirtualAwareMotionSource
import com.pavloglez.xcan.core.model.LocationTelemetrySource
import com.pavloglez.xcan.core.model.MotionSensorSource
import com.pavloglez.xcan.core.model.SensorRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSensorRepository(
        impl: SensorRepositoryImpl
    ): SensorRepository

    @Binds
    @Singleton
    abstract fun bindCanBusRepository(
        impl: CanBusRepositoryImpl
    ): CanBusRepository

    @Binds
    @Singleton
    abstract fun bindLocationTelemetrySource(
        impl: VirtualAwareLocationSource
    ): LocationTelemetrySource

    @Binds
    @Singleton
    abstract fun bindMotionSensorSource(
        impl: VirtualAwareMotionSource
    ): MotionSensorSource
}
