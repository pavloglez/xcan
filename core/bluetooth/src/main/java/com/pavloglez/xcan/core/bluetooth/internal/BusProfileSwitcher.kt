package com.pavloglez.xcan.core.bluetooth.internal

import com.pavloglez.xcan.core.bluetooth.BluetoothConstants
import com.pavloglez.xcan.core.bluetooth.ElmResponse
import com.pavloglez.xcan.core.bluetooth.ElmTransport
import com.pavloglez.xcan.core.model.CanBusProfile
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Switches between standard HS-CAN protocols (ELM327 ATSP) and
 * STN secondary CAN buses (MS-CAN Pins 3/11, SW-CAN Pin 1 via STP),
 * and reliably restores default OBD-II parameters on exit.
 */
@Singleton
class BusProfileSwitcher @Inject constructor(
    private val transport: ElmTransport
) {
    suspend fun applyProfile(profile: CanBusProfile): Result<Unit> {
        val caps = transport.adapterCapabilities.value
        if (profile.requiresStn && caps?.supportsSecondaryCan != true) {
            return Result.failure(
                IllegalStateException("${profile.displayName} requires an STN adapter (OBDLink MX+/CX or vLinker).")
            )
        }

        val stnCmd = profile.stnProtocolCmd
        val cmd = if (caps?.isStn == true && stnCmd != null) {
            stnCmd
        } else {
            profile.elmProtocolCmd
        }

        val response = transport.execute(cmd)
        return when (response) {
            is ElmResponse.Error -> Result.failure(
                IllegalStateException("Adapter rejected $cmd (${response.token})")
            )
            ElmResponse.Timeout -> Result.failure(
                IllegalStateException("Timed out switching bus profile ($cmd)")
            )
            else -> Result.success(Unit)
        }
    }

    suspend fun restoreObdDefaults() {
        val cmds = listOf(
            BluetoothConstants.CMD_CLEAR_CAN_FILTER,
            BluetoothConstants.CMD_DEFAULT_HEADER_OBD,
            BluetoothConstants.CMD_DEFAULT_TIMEOUT,
            BluetoothConstants.CMD_AUTO_FORMAT_ON,
            BluetoothConstants.CMD_HEADERS_OFF,
            BluetoothConstants.CMD_SPACES_OFF,
            BluetoothConstants.CMD_AUTO_PROTOCOL
        )
        for (cmd in cmds) {
            transport.execute(cmd, timeoutMs = 1_000L)
        }
        if (transport.adapterCapabilities.value?.isStn == true) {
            transport.execute(BluetoothConstants.CMD_STN_CLEAR_FILTERS, timeoutMs = 1_000L)
        }
    }
}
