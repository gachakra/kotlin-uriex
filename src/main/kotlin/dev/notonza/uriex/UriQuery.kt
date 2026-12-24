package dev.notonza.uriex

import dev.notonza.uriex.internal.RawSyntax
import dev.notonza.uriex.option.QueryKeyMatching

/**
 * One query field in raw or decoded text form. [UriQuery.fromPairs] validates fields as raw text.
 *
 * @property key field name, which may be empty.
 * @property value field value, or `null` if the field has no equals sign.
 */
public data class QueryField(public val key: String, public val value: String?)

/**
 * One percent-decoded query field, including arbitrary octets.
 *
 * @property key decoded key bytes.
 * @property value decoded value bytes, or `null` if the field has no equals sign.
 */
public data class DecodedQueryField(public val key: UriBytes, public val value: UriBytes?)

/**
 * An immutable raw URI query. Field order and duplicate keys are significant.
 * A literal `+` stays a plus sign in every decoded view.
 *
 * @property value exact query text, including any question marks supplied as data.
 * @property isEmpty whether the query has zero characters and therefore zero fields.
 */
public class UriQuery private constructor(public val value: String) {

    public val isEmpty: Boolean get() = value.isEmpty()

    /**
     * Splits on literal `&` and then on the first `=` in each field.
     * Preserves empty fields, duplicates and raw spelling. An empty query yields no fields.
     *
     * ```kotlin
     * UriQuery.parse("flag&x=a=b").pairs() // listOf(QueryField("flag", null), QueryField("x", "a=b"))
     * ```
     */
    public fun pairs(): List<QueryField> =
        if (isEmpty) emptyList() else value.split('&').map { field ->
            val boundary = field.indexOf('=')
            if (boundary < 0) QueryField(field, null)
            else QueryField(field.substring(0, boundary), field.substring(boundary + 1))
        }

    /**
     * Percent-decodes each key and present value after splitting the raw fields.
     * The resulting bytes can contain delimiters or invalid UTF-8.
     *
     * ```kotlin
     * val field = UriQuery.parse("x=%FF").decodedBytePairs().single()
     * field.value == UriBytes.of(byteArrayOf(-1)) // true
     * ```
     */
    public fun decodedBytePairs(): List<DecodedQueryField> = pairs().map {
        DecodedQueryField(UriBytes.decoded(it.key), it.value?.let(UriBytes::decoded))
    }

    /**
     * Reads all keys and present values from [decodedBytePairs] as strict UTF-8.
     *
     * ```kotlin
     * UriQuery.parse("q=a%26b+c").decodedPairs().single() // QueryField("q", "a&b+c")
     * ```
     *
     * @throws IllegalArgumentException if any decoded key or value contains invalid UTF-8.
     */
    public fun decodedPairs(): List<QueryField> = decodedBytePairs().map {
        QueryField(it.key.utf8(), it.value?.utf8())
    }

    /**
     * Returns the raw values for the exact raw [key] in occurrence order.
     * A missing key yields an empty list. A field without `=` contributes `null`.
     *
     * ```kotlin
     * UriQuery.parse("a&a=&%61=1&a=%2F").values("a") // listOf(null, "", "%2F")
     * ```
     */
    public fun values(key: String): List<String?> = pairs().filter { it.key == key }.map { it.value }

    /**
     * Matches [key] against decoded key bytes and returns decoded values in order.
     * Fields without `=` retain their `null` values.
     *
     * ```kotlin
     * val key = UriBytes.of(byteArrayOf(-1))
     * UriQuery.parse("%FF=%FE&%FF").decodedByteValues(key) // listOf(UriBytes.of(byteArrayOf(-2)), null)
     * ```
     */
    public fun decodedByteValues(key: UriBytes): List<UriBytes?> =
        decodedBytePairs().filter { it.key == key }.map { it.value }

    /**
     * Matches the UTF-8 bytes of [key] against decoded keys. Only matching values
     * are read as UTF-8 text, preserving their order and any `null` entries.
     *
     * ```kotlin
     * UriQuery.parse("a=1&%61=%2F&other=%FF").decodedValues("a") // listOf("1", "/")
     * ```
     *
     * @throws IllegalArgumentException if [key] contains an unpaired surrogate or a matching value
     *     contains invalid UTF-8.
     */
    public fun decodedValues(key: String): List<String?> =
        decodedByteValues(UriBytes.fromUtf8(key)).map { it?.utf8() }

    /**
     * Returns whether the exact raw [key] occurs, even without a value.
     *
     * ```kotlin
     * UriQuery.parse("flag").hasKey("flag") // true
     * ```
     */
    public fun hasKey(key: String): Boolean = values(key).isNotEmpty()

    /**
     * Returns whether any decoded key matches the UTF-8 bytes of [key].
     * The values need not be valid UTF-8.
     *
     * ```kotlin
     * UriQuery.parse("ids%5B%5D=10").hasDecodedKey("ids[]") // true
     * ```
     *
     * @throws IllegalArgumentException if [key] contains an unpaired surrogate.
     */
    public fun hasDecodedKey(key: String): Boolean = decodedByteValues(UriBytes.fromUtf8(key)).isNotEmpty()

    /**
     * Keeps every field matching [keys] in its original order and raw spelling.
     * [QueryKeyMatching.Decoded] compares decoded keys with the UTF-8 bytes of each selector.
     *
     * ```kotlin
     * val query = UriQuery.parse("tag=php&page=2&%74ag=uri")
     * query.only(listOf("tag"), QueryKeyMatching.Decoded).value // "tag=php&%74ag=uri"
     * ```
     *
     * @throws IllegalArgumentException if a decoded selector contains an unpaired surrogate or only a
     *     single empty field without a value would remain.
     */
    public fun only(keys: Iterable<String>, matching: QueryKeyMatching = QueryKeyMatching.Raw): UriQuery =
        select(keys, matching, true)

    /**
     * Removes every field matching [keys], preserving the order and raw spelling of the rest.
     * By default, selectors match raw keys exactly.
     *
     * ```kotlin
     * UriQuery.parse("a=1&%61=2&a=3").except(listOf("a")).value // "%61=2"
     * ```
     *
     * @throws IllegalArgumentException if a decoded selector contains an unpaired surrogate or only a
     *     single empty field without a value would remain.
     */
    public fun except(keys: Iterable<String>, matching: QueryKeyMatching = QueryKeyMatching.Raw): UriQuery =
        select(keys, matching, false)

    /**
     * Snapshots the selectors once. In decoded mode compare key bytes so an unrelated field
     * can contain invalid UTF-8. Filter the original fields to keep their spelling and order.
     * [UriQuery.fromPairs] rejects a lone empty valueless field because it would render as zero fields.
     */
    private fun select(keys: Iterable<String>, matching: QueryKeyMatching, retain: Boolean): UriQuery {
        val snapshot = keys.toSet()
        val decoded = if (matching == QueryKeyMatching.Decoded) snapshot.map(UriBytes::fromUtf8).toSet() else emptySet()
        return fromPairs(pairs().filter {
            val matches = if (matching == QueryKeyMatching.Raw) it.key in snapshot else UriBytes.decoded(it.key) in decoded
            matches == retain
        })
    }

    /**
     * Appends one raw field, preserving earlier occurrences and empty fields.
     * A `null` value omits the equals sign. Use [appendData] for unencoded text.
     *
     * ```kotlin
     * UriQuery.parse("tag=php&").append("tag", "a%26b").value // "tag=php&&tag=a%26b"
     * ```
     *
     * @throws IllegalArgumentException for invalid raw syntax, a literal `&` in either part, a literal
     *     `=` in [key] or a lone empty field without a value.
     */
    public fun append(key: String, value: String? = null): UriQuery =
        fromPairs(pairs() + QueryField(key, value))

    /**
     * Appends unencoded text as UTF-8, percent-encoding every byte outside the unreserved set.
     * A `null` value omits the equals sign. An empty string keeps it.
     *
     * ```kotlin
     * UriQuery.parse("").appendData("q", "a&b+c").value // "q=a%26b%2Bc"
     * ```
     *
     * @throws IllegalArgumentException for an unpaired surrogate or a lone empty field without a value.
     */
    public fun appendData(key: String, value: String? = null): UriQuery =
        appendBytes(UriBytes.fromUtf8(key), value?.let(UriBytes::fromUtf8))

    /**
     * Appends arbitrary bytes, percent-encoding every byte outside the unreserved set.
     * A `null` value omits the equals sign.
     *
     * ```kotlin
     * val bytes = UriBytes.of(byteArrayOf(-1))
     * UriQuery.parse("").appendBytes(UriBytes.fromUtf8("x"), bytes).value // "x=%FF"
     * ```
     *
     * @throws IllegalArgumentException if the result would be a lone empty field without a value.
     */
    public fun appendBytes(key: UriBytes, value: UriBytes? = null): UriQuery =
        append(RawSyntax.encode(key.toByteArray()), value?.let { RawSyntax.encode(it.toByteArray()) })

    /**
     * Compares the exact raw query text, including field order and escape spelling.
     *
     * ```kotlin
     * UriQuery.parse("flag") == UriQuery.parse("flag=") // false
     * ```
     */
    override fun equals(other: Any?): Boolean = other is UriQuery && value == other.value

    /**
     * Computes the hash from the exact raw query text.
     *
     * ```kotlin
     * UriQuery.parse("q=%2f").hashCode() == "q=%2f".hashCode() // true
     * ```
     */
    override fun hashCode(): Int = value.hashCode()

    /**
     * Returns the raw [value] without adding a query delimiter.
     *
     * ```kotlin
     * UriQuery.parse("q=%2f&flag").toString() // "q=%2f&flag"
     * ```
     */
    override fun toString(): String = value

    public companion object {

        /**
         * Validates [raw] as a standalone query and preserves its spelling.
         * A leading `?` is part of the data.
         *
         * ```kotlin
         * UriQuery.parse("?x=/a").value // "?x=/a"
         * ```
         *
         * @throws IllegalArgumentException for invalid query characters or malformed percent escapes.
         */
        public fun parse(raw: String): UriQuery {
            RawSyntax.validate(raw, RawSyntax.QUERY)
            return UriQuery(raw)
        }

        /**
         * Joins ordered raw fields with `&`, preserving duplicates and percent escapes.
         * A `null` value omits the equals sign. An empty list gives the empty query.
         *
         * ```kotlin
         * val fields = listOf(QueryField("flag", null), QueryField("flag", ""))
         * UriQuery.fromPairs(fields).value // "flag&flag="
         * ```
         *
         * @throws IllegalArgumentException for invalid raw syntax, literal `&` in a key or value, literal
         *     `=` in a key or a lone empty field without a value.
         */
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
