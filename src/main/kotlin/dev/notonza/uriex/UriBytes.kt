package dev.notonza.uriex

import dev.notonza.uriex.internal.RawSyntax

/**
 * Immutable URI octets, including sequences that cannot be read as UTF-8.
 *
 * @property size number of octets in this value.
 */
public class UriBytes private constructor(private val bytes: ByteArray) {

    public val size: Int get() = bytes.size

    /**
     * Returns a copy that can be modified independently of this value.
     *
     * ```kotlin
     * val bytes = UriBytes.fromUtf8("A")
     * bytes.toByteArray()[0] = 0
     * bytes.utf8() // "A"
     * ```
     */
    public fun toByteArray(): ByteArray = bytes.copyOf()

    /**
     * Decodes the octets as strict UTF-8.
     *
     * ```kotlin
     * UriBytes.of(byteArrayOf(65, 43, 66)).utf8() // "A+B"
     * ```
     *
     * @throws IllegalArgumentException if the octets contain malformed UTF-8.
     */
    public fun utf8(): String = RawSyntax.strictUtf8(bytes)

    /**
     * Compares octets in order, regardless of how the two values were created.
     *
     * ```kotlin
     * UriBytes.fromUtf8("A") == UriBytes.of(byteArrayOf(65)) // true
     * ```
     */
    override fun equals(other: Any?): Boolean = other is UriBytes && bytes.contentEquals(other.bytes)

    /**
     * Computes the hash from the octets in order.
     *
     * ```kotlin
     * UriBytes.of(byteArrayOf(-1, 0)).hashCode() == byteArrayOf(-1, 0).contentHashCode() // true
     * ```
     */
    override fun hashCode(): Int = bytes.contentHashCode()

    public companion object {

        /**
         * Copies [bytes] without interpreting them as text.
         *
         * ```kotlin
         * val source = byteArrayOf(-1, 0)
         * val bytes = UriBytes.of(source)
         * source[0] = 0
         * bytes.toByteArray().first().toInt() // -1
         * ```
         */
        public fun of(bytes: ByteArray): UriBytes = UriBytes(bytes.copyOf())

        /**
         * Encodes [text] as UTF-8. Percent signs are ordinary characters.
         *
         * ```kotlin
         * UriBytes.fromUtf8("日").size // 3
         * ```
         *
         * @throws IllegalArgumentException if [text] contains an unpaired surrogate.
         */
        public fun fromUtf8(text: String): UriBytes = UriBytes(RawSyntax.utf8Bytes(text))

        /**
         * Decodes a validated segment or query field as octets. Defers UTF-8 checks until [UriBytes.utf8]
         * so callers can still inspect invalid text byte for byte.
         */
        internal fun decoded(raw: String): UriBytes = UriBytes(RawSyntax.decode(raw))
    }
}
