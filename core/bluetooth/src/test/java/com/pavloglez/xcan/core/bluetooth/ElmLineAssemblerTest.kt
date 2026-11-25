package com.pavloglez.xcan.core.bluetooth

import com.pavloglez.xcan.core.bluetooth.internal.ElmLineAssembler
import com.pavloglez.xcan.core.bluetooth.internal.ElmToken
import org.junit.Assert.assertEquals
import org.junit.Test

class ElmLineAssemblerTest {

    @Test
    fun `reassembles fragmented BLE MTU chunks into complete lines and prompt`() {
        val assembler = ElmLineAssembler()

        val t1 = assembler.feed("7E8064".toByteArray())
        val t2 = assembler.feed("100BE3EB813\r".toByteArray())
        val t3 = assembler.feed("7E906410080000000\r>".toByteArray())

        assertEquals(emptyList<ElmToken>(), t1)
        assertEquals(listOf(ElmToken.Line("7E8064100BE3EB813")), t2)
        assertEquals(
            listOf(
                ElmToken.Line("7E906410080000000"),
                ElmToken.Prompt
            ),
            t3
        )
    }

    @Test
    fun `strips NUL padding and handles prompt without preceding carriage return`() {
        val assembler = ElmLineAssembler()
        val tokens = assembler.feed("\u0000ELM327 v1.5>".toByteArray())

        assertEquals(
            listOf(
                ElmToken.Line("ELM327 v1.5"),
                ElmToken.Prompt
            ),
            tokens
        )
    }

    @Test
    fun `clear drops incomplete buffered fragment`() {
        val assembler = ElmLineAssembler()
        assembler.feed("PARTIAL".toByteArray())
        assembler.clear()
        val tokens = assembler.feed("OK\r>".toByteArray())

        assertEquals(listOf(ElmToken.Line("OK"), ElmToken.Prompt), tokens)
    }
}
