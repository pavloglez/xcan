package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.bluetooth.internal.BleLink
import com.pavloglez.xcan.core.bluetooth.internal.BleLinkFactory
import com.pavloglez.xcan.core.bluetooth.internal.DiscoveredGattService
import com.pavloglez.xcan.core.bluetooth.internal.GattProfile
import com.pavloglez.xcan.core.bluetooth.internal.KableElmTransport
import com.pavloglez.xcan.core.model.AdapterChipset
import com.pavloglez.xcan.core.model.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KableElmTransportTest {

    private class TestDispatcherProvider(private val dispatcher: TestDispatcher) : DispatcherProvider {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
    }

    private class FakeBleLink(
        private val services: List<DiscoveredGattService>,
        private val handler: (command: String, emit: (String) -> Unit) -> Unit
    ) : BleLink {
        private val rxChannel = Channel<ByteArray>(Channel.UNLIMITED)
        private val disconnected = MutableStateFlow(false)
        val writtenCommands = mutableListOf<String>()

        override val isDisconnected: Flow<Boolean> = disconnected

        override suspend fun connect() {
            disconnected.value = false
        }

        override suspend fun disconnect() {
            disconnected.value = true
        }

        override fun discoveredServices(): List<DiscoveredGattService> = services

        override fun observe(profile: GattProfile): Flow<ByteArray> = rxChannel.consumeAsFlow()

        override suspend fun write(profile: GattProfile, data: ByteArray) {
            val raw = String(data, Charsets.US_ASCII)
            writtenCommands.add(raw)
            handler(raw.trimEnd('\r')) { chunk ->
                rxChannel.trySend(chunk.toByteArray(Charsets.US_ASCII))
            }
        }
    }

    @Test
    fun `connect handshakes in order and detects STN capabilities`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakeLink = FakeBleLink(
            services = listOf(
                DiscoveredGattService(
                    "000018F0-0000-1000-8000-00805F9B34FB",
                    listOf(
                        "00002AF0-0000-1000-8000-00805F9B34FB",
                        "00002AF1-0000-1000-8000-00805F9B34FB"
                    )
                )
            )
        ) { cmd, emit ->
            when (cmd) {
                "ATZ" -> {
                    emit("ELM32")
                    emit("7 v1.4b\r>")
                }
                "ATI" -> emit("ELM327 v1.4b\r>")
                "STI" -> emit("STN2255 v5.6.5\r>")
                "STDI" -> emit("OBDLink MX+\r>")
                else -> emit("OK\r>")
            }
        }

        val factory = object : BleLinkFactory {
            override fun create(scope: CoroutineScope, macAddress: String): BleLink = fakeLink
        }
        val transport = KableElmTransport(factory, TestDispatcherProvider(dispatcher))

        transport.connect("AA:BB:CC:DD:EE:FF")

        assertEquals(TransportState.Ready, transport.state.value)
        val caps = transport.adapterCapabilities.value
        assertEquals(AdapterChipset.STN, caps?.chipset)
        assertTrue(caps?.supportsStma == true)
        assertTrue(caps?.supportsSecondaryCan == true)
        assertEquals("OBDLink/vLinker (18F0)", caps?.gattProfileName)
        transport.disconnect()
    }

    @Test
    fun `execute serializes concurrent calls and handles chunked responses`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakeLink = FakeBleLink(emptyList()) { cmd, emit ->
            when (cmd) {
                "010C" -> {
                    emit("410C")
                    emit("1AF8\r>")
                }
                "010D" -> emit("410D32\r>")
                "STI" -> emit("?\r>")
                "ATI" -> emit("ELM327 v1.5\r>")
                else -> emit("OK\r>")
            }
        }
        val factory = object : BleLinkFactory {
            override fun create(scope: CoroutineScope, macAddress: String): BleLink = fakeLink
        }
        val transport = KableElmTransport(factory, TestDispatcherProvider(dispatcher))
        transport.connect("00:11:22:33:44:55")

        val r1 = async { transport.execute("010C") }
        val r2 = async { transport.execute("010D") }

        assertEquals(ElmResponse.Lines(listOf("410C1AF8")), r1.await())
        assertEquals(ElmResponse.Lines(listOf("410D32")), r2.await())
        assertEquals(AdapterChipset.ELM327, transport.adapterCapabilities.value?.chipset)
        transport.disconnect()
    }

    @Test
    fun `stream exits cleanly by sending carriage return and restoring Ready state`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakeLink = FakeBleLink(emptyList()) { cmd, emit ->
            when (cmd) {
                "ATMA" -> {
                    emit("7E8064100BE3EB813\r")
                    emit("7E906410080000000\r")
                    emit("7EA03410C1AF8\r")
                }
                "" -> emit("STOPPED\r>")
                "STI" -> emit("?\r>")
                "ATI" -> emit("ELM327 v1.5\r>")
                else -> emit("OK\r>")
            }
        }
        val factory = object : BleLinkFactory {
            override fun create(scope: CoroutineScope, macAddress: String): BleLink = fakeLink
        }
        val transport = KableElmTransport(factory, TestDispatcherProvider(dispatcher))
        transport.connect("00:11:22:33:44:55")

        val frames = transport.stream(
            setupCommands = listOf("ATH1", "ATS0", "ATD0"),
            monitorCommand = "ATMA"
        ).take(2).toList()

        assertEquals(listOf("7E8064100BE3EB813", "7E906410080000000"), frames)
        assertEquals(TransportState.Ready, transport.state.value)
        assertTrue(fakeLink.writtenCommands.last() == "\r")
        transport.disconnect()
    }
}
