package dev.notonza.uriex.internal

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.io.ByteArrayOutputStream

internal object RawSyntax {

    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    private const val SUB_DELIMS = "!$&'()*+,;="

    const val USER_INFO = UNRESERVED + SUB_DELIMS + ":"
    const val REG_NAME  = UNRESERVED + SUB_DELIMS
    const val PATH      = USER_INFO + "@/"
    const val QUERY     = PATH + "?"

    private const val HEX = "0123456789ABCDEF"

    fun validate(raw: String, allowed: String) {
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '%') {
                require(i + 2 < raw.length && hex(raw[i + 1]) >= 0 && hex(raw[i + 2]) >= 0) {
                    "Invalid URI percent escape."
                }
                i += 3
            } else {
                require(c in allowed) { "Invalid raw URI component." }
                i++
            }
        }
    }

    private fun hex(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'A'..'F' -> c - 'A' + 10
        in 'a'..'f' -> c - 'a' + 10
        else        -> -1
    }

    fun decode(raw: String): ByteArray {
        val output = ByteArrayOutputStream(raw.length)
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '%') {
                output.write(hex(raw[i + 1]) * 16 + hex(raw[i + 2]))
                i += 3
            } else {
                output.write(raw[i].code)
                i++
            }
        }
        return output.toByteArray()
    }

    fun utf8Bytes(text: String): ByteArray {
        val buffer = try {
            Charsets.UTF_8.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(text))
        } catch (_: CharacterCodingException) {
            throw IllegalArgumentException("Invalid Unicode data.")
        }
        return ByteArray(buffer.remaining()).also { buffer.get(it) }
    }

    fun strictUtf8(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        throw IllegalArgumentException("URI octets are not valid UTF-8.")
    }

    fun encode(bytes: ByteArray): String = buildString {
        for (byte in bytes) {
            val octet = byte.toInt() and 0xff
            if (octet.toChar() in UNRESERVED) {
                append(octet.toChar())
            } else {
                append('%')
                append(HEX[octet ushr 4])
                append(HEX[octet and 15])
            }
        }
    }

    /** Decode only ASCII unreserved octets; uppercase all other percent triplets. */
    fun normalizePercentEncoding(raw: String): String = buildString {
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '%') {
                val octet = hex(raw[i + 1]) * 16 + hex(raw[i + 2])
                if (octet.toChar() in UNRESERVED) {
                    append(octet.toChar())
                } else {
                    append('%')
                    append(HEX[octet ushr 4])
                    append(HEX[octet and 15])
                }
                i += 3
            } else {
                append(raw[i++])
            }
        }
    }

    fun lowerHost(raw: String): String = buildString {
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '%') {
                append(raw, i, i + 3)
                i += 3
            } else {
                append(raw[i].lowercaseChar())
                i++
            }
        }
    }
}
