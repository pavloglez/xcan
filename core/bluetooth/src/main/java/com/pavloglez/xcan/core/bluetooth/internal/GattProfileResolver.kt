package com.pavloglez.xcan.core.bluetooth.internal

data class GattProfile(
    val name: String,
    val serviceUuid: String,
    val rxCharacteristicUuid: String,
    val txCharacteristicUuid: String
)

data class DiscoveredGattService(
    val serviceUuid: String,
    val characteristicUuids: List<String>
)

/**
 * Resolves the appropriate BLE GATT UART service & RX/TX characteristics
 * across common ELM327 and STN/OBDLink adapters.
 */
object GattProfileResolver {

    val KNOWN_PROFILES: List<GattProfile> = listOf(
        // OBDLink CX / vLinker MC+ / STN2255 BLE
        GattProfile(
            name = "OBDLink/vLinker (18F0)",
            serviceUuid = "000018F0-0000-1000-8000-00805F9B34FB",
            rxCharacteristicUuid = "00002AF0-0000-1000-8000-00805F9B34FB",
            txCharacteristicUuid = "00002AF1-0000-1000-8000-00805F9B34FB"
        ),
        // Standard ELM327 BLE (Vgate iCar Pro, Veepeak, etc.)
        GattProfile(
            name = "ELM327 Standard (FFF0)",
            serviceUuid = "0000FFF0-0000-1000-8000-00805F9B34FB",
            rxCharacteristicUuid = "0000FFF1-0000-1000-8000-00805F9B34FB",
            txCharacteristicUuid = "0000FFF2-0000-1000-8000-00805F9B34FB"
        ),
        // HM-10 / JDY / generic ELM327 single-characteristic UART
        GattProfile(
            name = "HM-10 UART (FFE0)",
            serviceUuid = "0000FFE0-0000-1000-8000-00805F9B34FB",
            rxCharacteristicUuid = "0000FFE1-0000-1000-8000-00805F9B34FB",
            txCharacteristicUuid = "0000FFE1-0000-1000-8000-00805F9B34FB"
        ),
        // Nordic UART Service (NUS) used by some custom BLE CAN bridges
        GattProfile(
            name = "Nordic UART (NUS)",
            serviceUuid = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E",
            rxCharacteristicUuid = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E",
            txCharacteristicUuid = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
        )
    )

    val DEFAULT_PROFILE: GattProfile = KNOWN_PROFILES[1] // FFF0 fallback

    fun resolve(discoveredServices: List<DiscoveredGattService>): GattProfile {
        if (discoveredServices.isEmpty()) return DEFAULT_PROFILE

        for (profile in KNOWN_PROFILES) {
            val matchingService = discoveredServices.firstOrNull {
                it.serviceUuid.equals(profile.serviceUuid, ignoreCase = true)
            } ?: continue

            val hasRx = matchingService.characteristicUuids.any {
                it.equals(profile.rxCharacteristicUuid, ignoreCase = true)
            }
            val hasTx = matchingService.characteristicUuids.any {
                it.equals(profile.txCharacteristicUuid, ignoreCase = true)
            }
            if (hasRx && hasTx) {
                return profile
            }
        }
        return DEFAULT_PROFILE
    }
}
