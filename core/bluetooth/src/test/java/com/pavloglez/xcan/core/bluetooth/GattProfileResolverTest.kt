package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.bluetooth.internal.DiscoveredGattService
import com.pavloglez.xcan.core.bluetooth.internal.GattProfileResolver
import org.junit.Assert.assertEquals
import org.junit.Test

class GattProfileResolverTest {

    @Test
    fun `resolves OBDLink 18F0 profile when present`() {
        val services = listOf(
            DiscoveredGattService(
                serviceUuid = "000018f0-0000-1000-8000-00805f9b34fb",
                characteristicUuids = listOf(
                    "00002af0-0000-1000-8000-00805f9b34fb",
                    "00002af1-0000-1000-8000-00805f9b34fb"
                )
            )
        )
        val profile = GattProfileResolver.resolve(services)
        assertEquals("OBDLink/vLinker (18F0)", profile.name)
    }

    @Test
    fun `resolves HM-10 FFE0 single-char profile when present`() {
        val services = listOf(
            DiscoveredGattService(
                serviceUuid = "0000FFE0-0000-1000-8000-00805F9B34FB",
                characteristicUuids = listOf("0000FFE1-0000-1000-8000-00805F9B34FB")
            )
        )
        val profile = GattProfileResolver.resolve(services)
        assertEquals("HM-10 UART (FFE0)", profile.name)
        assertEquals(profile.rxCharacteristicUuid, profile.txCharacteristicUuid)
    }

    @Test
    fun `falls back to default FFF0 profile when no known services match`() {
        val profile = GattProfileResolver.resolve(emptyList())
        assertEquals(GattProfileResolver.DEFAULT_PROFILE, profile)
    }
}
