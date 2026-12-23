package dev.notonza.uriex

import dev.notonza.uriex.internal.RawSyntax

/** Immutable URI octets. A UTF-8 interpretation is explicit and rejects malformed text. */
public class UriBytes private constructor(private val bytes: ByteArray) {

    public val size: Int get() = bytes.size

    public fun toByteArray(): ByteArray = bytes.copyOf()
    public fun utf8(): String = RawSyntax.strictUtf8(bytes)

    override fun equals(other: Any?): Boolean = other is UriBytes && bytes.contentEquals(other.bytes)
    override fun hashCode(): Int = bytes.contentHashCode()

    public companion object {
        public fun of(bytes: ByteArray): UriBytes = UriBytes(bytes.copyOf())
        public fun fromUtf8(text: String): UriBytes = UriBytes(RawSyntax.utf8Bytes(text))
        internal fun decoded(raw: String): UriBytes = UriBytes(RawSyntax.decode(raw))
    }
}
