package com.pavloglez.xcan.core.bluetooth.internal

import com.juul.kable.Characteristic
import com.juul.kable.Peripheral
import com.juul.kable.State
import com.juul.kable.WriteType
import com.juul.kable.characteristicOf
import com.juul.kable.peripheral
import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.internal.virtual.VirtualElmBleLink
import com.pavloglez.xcan.core.bluetooth.internal.virtual.VirtualVehicleEngine
import com.pavloglez.xcan.core.model.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Low-level BLE link abstraction wrapping Kable [Peripheral] so transport logic
 * can be deterministically unit-tested without Android BLE hardware.
 */
interface BleLink {
    val isDisconnected: Flow<Boolean>
    suspend fun connect()
    suspend fun disconnect()
    fun discoveredServices(): List<DiscoveredGattService>
    fun observe(profile: GattProfile): Flow<ByteArray>
    suspend fun write(profile: GattProfile, data: ByteArray)
}

interface BleLinkFactory {
    fun create(scope: CoroutineScope, macAddress: String): BleLink
}

@Singleton
class KableBleLinkFactory @Inject constructor(
    private val virtualVehicleEngine: VirtualVehicleEngine,
    private val dispatcherProvider: DispatcherProvider
) : BleLinkFactory {
    override fun create(scope: CoroutineScope, macAddress: String): BleLink {
        return if (macAddress == BluetoothConstants.VIRTUAL_ADAPTER_ADDRESS) {
            VirtualElmBleLink(
                scope = scope,
                engine = virtualVehicleEngine,
                dispatcherProvider = dispatcherProvider
            )
        } else {
            KableBleLink(scope.peripheral(macAddress))
        }
    }
}

private class KableBleLink(
    private val peripheral: Peripheral
) : BleLink {

    override val isDisconnected: Flow<Boolean> =
        peripheral.state.map { it is State.Disconnected }

    override suspend fun connect() {
        peripheral.connect()
    }

    override suspend fun disconnect() {
        peripheral.disconnect()
    }

    override fun discoveredServices(): List<DiscoveredGattService> {
        return peripheral.services.orEmpty().map { service ->
            DiscoveredGattService(
                serviceUuid = service.serviceUuid.toString(),
                characteristicUuids = service.characteristics.map { it.characteristicUuid.toString() }
            )
        }
    }

    override fun observe(profile: GattProfile): Flow<ByteArray> {
        val rxChar: Characteristic = characteristicOf(
            service = profile.serviceUuid,
            characteristic = profile.rxCharacteristicUuid
        )
        return peripheral.observe(rxChar)
    }

    override suspend fun write(profile: GattProfile, data: ByteArray) {
        val txChar: Characteristic = characteristicOf(
            service = profile.serviceUuid,
            characteristic = profile.txCharacteristicUuid
        )
        peripheral.write(txChar, data, WriteType.WithResponse)
    }
}
