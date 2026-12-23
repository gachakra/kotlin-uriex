package dev.notonza.uriex

import dev.notonza.uriex.internal.RawSyntax
import dev.notonza.uriex.option.QueryKeyMatching

/** An inspection/assembly field. Validity is checked when constructing a UriQuery. */
public data class QueryField(public val key: String, public val value: String?)

/** Lossless percent-decoded octets; absent values remain null. */
public data class DecodedQueryField(public val key: UriBytes, public val value: UriBytes?)

/** Ordered URI query, not form encoding or a map. No leading question-mark delimiter is stripped. */
public class UriQuery private constructor(public val value: String) {

    public val isEmpty: Boolean get() = value.isEmpty()

    public fun pairs(): List<QueryField> =
        if (isEmpty) emptyList() else value.split('&').map { field ->
            val boundary = field.indexOf('=')
            if (boundary < 0) QueryField(field, null)
            else QueryField(field.substring(0, boundary), field.substring(boundary + 1))
        }

    public fun decodedBytePairs(): List<DecodedQueryField> = pairs().map {
        DecodedQueryField(UriBytes.decoded(it.key), it.value?.let(UriBytes::decoded))
    }

    /** Strict UTF-8 interpretation. Invalid octets are never replaced. */
    public fun decodedPairs(): List<QueryField> = decodedBytePairs().map {
        QueryField(it.key.utf8(), it.value?.utf8())
    }

    public fun values(key: String): List<String?> = pairs().filter { it.key == key }.map { it.value }
    public fun decodedByteValues(key: UriBytes): List<UriBytes?> =
        decodedBytePairs().filter { it.key == key }.map { it.value }
    public fun decodedValues(key: String): List<String?> =
        decodedByteValues(UriBytes.fromUtf8(key)).map { it?.utf8() }

    public fun hasKey(key: String): Boolean = values(key).isNotEmpty()
    public fun hasDecodedKey(key: String): Boolean = decodedByteValues(UriBytes.fromUtf8(key)).isNotEmpty()

    public fun only(keys: Iterable<String>, matching: QueryKeyMatching = QueryKeyMatching.Raw): UriQuery =
        select(keys, matching, true)
    public fun except(keys: Iterable<String>, matching: QueryKeyMatching = QueryKeyMatching.Raw): UriQuery =
        select(keys, matching, false)

    private fun select(keys: Iterable<String>, matching: QueryKeyMatching, retain: Boolean): UriQuery {
        val snapshot = keys.toSet()
        val decoded = if (matching == QueryKeyMatching.Decoded) snapshot.map(UriBytes::fromUtf8).toSet() else emptySet()
        return fromPairs(pairs().filter {
            val matches = if (matching == QueryKeyMatching.Raw) it.key in snapshot else UriBytes.decoded(it.key) in decoded
            matches == retain
        })
    }

    public fun append(key: String, value: String? = null): UriQuery =
        fromPairs(pairs() + QueryField(key, value))

    public fun appendData(key: String, value: String? = null): UriQuery =
        appendBytes(UriBytes.fromUtf8(key), value?.let(UriBytes::fromUtf8))

    public fun appendBytes(key: UriBytes, value: UriBytes? = null): UriQuery =
        append(RawSyntax.encode(key.toByteArray()), value?.let { RawSyntax.encode(it.toByteArray()) })

    override fun equals(other: Any?): Boolean = other is UriQuery && value == other.value
    override fun hashCode(): Int = value.hashCode()
    override fun toString(): String = value

    public companion object {

        public fun parse(raw: String): UriQuery {
            RawSyntax.validate(raw, RawSyntax.QUERY)
            return UriQuery(raw)
        }

        public fun fromPairs(pairs: List<QueryField>): UriQuery {
            val fields = pairs.map {
                require('&' !in it.key && '=' !in it.key && (it.value == null || '&' !in it.value)) {
                    "Raw query field contains a structural separator."
                }
                // Validate independently so a percent escape cannot cross a field boundary.
                RawSyntax.validate(it.key, RawSyntax.QUERY)
                it.value?.let { value -> RawSyntax.validate(value, RawSyntax.QUERY) }
                it.key + (it.value?.let { value -> "=$value" } ?: "")
            }
            require(fields != listOf("")) { "A single empty valueless query field has no raw representation." }
            return parse(fields.joinToString("&"))
        }
    }
}
