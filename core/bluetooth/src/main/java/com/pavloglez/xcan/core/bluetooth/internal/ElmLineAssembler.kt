package com.pavloglez.xcan.core.bluetooth.internal

sealed interface ElmToken {
    data class Line(val text: String) : ElmToken
    data object Prompt : ElmToken
}

/**
 * Stateful stream parser that reassembles fragmented BLE MTU chunks
 * into complete ELM327/STN response lines and '>' prompt events.
 */
class ElmLineAssembler {

    private val buffer = StringBuilder()

    fun feed(chunk: ByteArray): List<ElmToken> {
        if (chunk.isEmpty()) return emptyList()
        return feed(String(chunk, Charsets.US_ASCII))
    }

    fun feed(text: String): List<ElmToken> {
        if (text.isEmpty()) return emptyList()
        val tokens = mutableListOf<ElmToken>()

        for (ch in text) {
            when (ch) {
                '\r', '\n' -> {
                    flushLine(tokens)
                }
                '>' -> {
                    flushLine(tokens)
                    tokens.add(ElmToken.Prompt)
                }
                '\u0000' -> {
                    // Ignore NUL padding bytes sent by some ELM clones
                }
                else -> {
                    buffer.append(ch)
                }
            }
        }
        return tokens
    }

    fun clear() {
        buffer.setLength(0)
    }

    private fun flushLine(out: MutableList<ElmToken>) {
        if (buffer.isEmpty()) return
        val line = buffer.toString().trim()
        buffer.setLength(0)
        if (line.isNotEmpty()) {
            out.add(ElmToken.Line(line))
        }
    }
}
