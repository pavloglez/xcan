package com.pavloglez.xcan.core.bluetooth.di

import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.bluetooth.CanBusDataSource
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.bluetooth.VirtualTelemetryProvider
import com.pavloglez.xcan.core.bluetooth.internal.BleDataSourceImpl
import com.pavloglez.xcan.core.bluetooth.internal.BleLinkFactory
import com.pavloglez.xcan.core.bluetooth.internal.CanBusDataSourceImpl
import com.pavloglez.xcan.core.bluetooth.internal.KableBleLinkFactory
import com.pavloglez.xcan.core.bluetooth.internal.KableElmTransport
import com.pavloglez.xcan.core.bluetooth.internal.virtual.VirtualVehicleEngine
import com.pavloglez.xcan.core.model.DispatcherProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BluetoothModule {

    @Binds
    abstract fun bindBleLinkFactory(
        factory: KableBleLinkFactory
    ): BleLinkFactory

    @Binds
    abstract fun bindElmTransport(
        transport: KableElmTransport
    ): ElmTransport

    @Binds
    abstract fun bindBleDataSource(
        bleDataSourceImpl: BleDataSourceImpl
    ): BleDataSource

    @Binds
    abstract fun bindCanBusDataSource(
        canBusDataSourceImpl: CanBusDataSourceImpl
    ): CanBusDataSource

    @Binds
    abstract fun bindVirtualTelemetryProvider(
        virtualVehicleEngine: VirtualVehicleEngine
    ): VirtualTelemetryProvider

    companion object {
        @Provides
        @Singleton
        fun provideVirtualVehicleEngine(
            dispatcherProvider: DispatcherProvider
        ): VirtualVehicleEngine {
            return VirtualVehicleEngine(dispatcherProvider)
        }
    }
}
