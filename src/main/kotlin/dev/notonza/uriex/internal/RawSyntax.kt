package dev.notonza.uriex.internal

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.io.ByteArrayOutputStream

/**
 * Defines the literal ASCII characters allowed in each component and converts between
 * raw text, octets and UTF-8. [validate] checks percent triplets separately so an escaped
 * delimiter can be carried as data. Queries and fragments share the same character set.
 */
internal object RawSyntax {

    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    private const val SUB_DELIMS = "!$&'()*+,;="

    const val USER_INFO = UNRESERVED + SUB_DELIMS + ":"
    const val REG_NAME  = UNRESERVED + SUB_DELIMS
    const val PATH      = USER_INFO + "@/"
    const val QUERY     = PATH + "?"

    private const val HEX = "0123456789ABCDEF"

    /**
     * Checks each literal against [allowed] and consumes each percent escape as one complete triplet.
     * Valid escapes may represent any octet, including bytes that are invalid in UTF-8.
     *
     * @throws IllegalArgumentException for a disallowed literal or malformed escape.
     */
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

    /** Returns the digit value or `-1` so [validate] can reject a non-hexadecimal character. */
    private fun hex(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'A'..'F' -> c - 'A' + 10
        in 'a'..'f' -> c - 'a' + 10
        else        -> -1
    }

    /**
     * Decodes already validated ASCII text into octets. Split the raw fields first so an escaped
     * delimiter such as `%26` stays inside its field. A literal `+` yields the plus byte.
     */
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

    /**
     * Encodes text before percent escaping. Rejects unpaired surrogates to avoid replacing input.
     *
     * @throws IllegalArgumentException if the input is malformed UTF-16.
     */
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

    /**
     * Interprets decoded octets only when a caller requests a text view.
     *
     * @throws IllegalArgumentException if the bytes cannot be decoded as UTF-8 without replacement.
     */
    fun strictUtf8(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        throw IllegalArgumentException("URI octets are not valid UTF-8.")
    }

    /**
     * Escapes all data bytes outside the ASCII unreserved set using uppercase hex digits.
     * A slash becomes `%2F` and a percent sign becomes `%25`, even in data that looks pre-escaped.
     */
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

    /**
     * Normalizes escapes in validated raw text. Decode only unreserved ASCII octets and uppercase
     * the hex digits in all remaining escapes. For example, `%7e%2f` becomes `~%2F`.
     */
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

    /**
     * Lowercases literal letters in a validated host and copies percent triplets verbatim.
     * This lets a case policy preserve the spelling of escapes independently of normalization.
     */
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
