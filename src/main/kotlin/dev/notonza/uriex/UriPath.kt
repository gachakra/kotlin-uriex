package dev.notonza.uriex

import dev.notonza.uriex.internal.RawSyntax
import dev.notonza.uriex.policy.RepeatedPathSlashes

/**
 * An immutable raw path independent of any enclosing URI.
 *
 * @property value the exact path spelling, including escapes and empty segments.
 * @property isEmpty whether the path contains no characters.
 * @property isRoot whether the path is exactly `/`.
 * @property isAbsolute whether the path starts with a literal slash.
 * @property isRelative whether the path is nonempty and has no leading slash.
 * @property hasLeadingSlash the same path-form test as [isAbsolute].
 * @property hasTrailingSlash whether the path ends with a literal slash, including the root.
 */
public class UriPath private constructor(public val value: String) {

    public val isEmpty:    Boolean get() = value.isEmpty()
    public val isRoot:     Boolean get() = value == "/"
    public val isAbsolute: Boolean get() = value.startsWith('/')
    public val isRelative: Boolean get() = !isEmpty && !isAbsolute

    public val hasLeadingSlash:  Boolean get() = isAbsolute
    public val hasTrailingSlash: Boolean get() = value.endsWith('/')

    /**
     * Returns raw segments after removing one leading slash. Empty segments count.
     * The empty path has no segments and the root has one empty segment.
     *
     * ```kotlin
     * UriPath.parse("/a//b/").segments() // listOf("a", "", "b", "")
     * ```
     */
    public fun segments(): List<String> =
        if (isEmpty) emptyList() else value.removePrefix("/").split('/')

    /**
     * Decodes percent escapes within each segment, preserving arbitrary octets.
     *
     * ```kotlin
     * UriPath.parse("/%FF").decodedByteSegments().single() == UriBytes.of(byteArrayOf(-1)) // true
     * ```
     */
    public fun decodedByteSegments(): List<UriBytes> = segments().map(UriBytes::decoded)

    /**
     * Decodes each segment as strict UTF-8. An escaped slash stays inside its segment
     * and a literal plus sign stays a plus sign.
     *
     * ```kotlin
     * UriPath.parse("/a%2Fb/c+d").decodedSegments() // listOf("a/b", "c+d")
     * ```
     *
     * @throws IllegalArgumentException if a decoded segment contains invalid UTF-8.
     */
    public fun decodedSegments(): List<String> = decodedByteSegments().map(UriBytes::utf8)

    /**
     * Joins the raw [path] after this path. Nonempty paths share or insert one slash
     * at the boundary. An empty operand leaves the other path unchanged.
     *
     * ```kotlin
     * UriPath.parse("/shop/").append("items/detail").value // "/shop/items/detail"
     * ```
     *
     * @throws IllegalArgumentException if [path] contains a malformed escape or an invalid path
     *     character.
     */
    public fun append(path: String): UriPath = append(parse(path))

    /**
     * Joins [path] after this path, sharing at most one slash at the boundary.
     * All other slashes and percent escapes retain their spelling.
     *
     * ```kotlin
     * UriPath.parse("/a//").append(UriPath.parse("//b/")).value // "/a///b/"
     * ```
     */
    public fun append(path: UriPath): UriPath = parse(join(value, path.value))

    /**
     * Joins the raw [path] before this path, keeping the result rooted if either path is rooted.
     *
     * ```kotlin
     * UriPath.parse("/orders").prepend("v2").value // "/v2/orders"
     * ```
     *
     * @throws IllegalArgumentException if [path] contains a malformed escape or an invalid path
     *     character.
     */
    public fun prepend(path: String): UriPath = prepend(parse(path))

    /**
     * Prefixes this path with [path] using the same slash boundary as [append].
     * A rooted prefix can make a relative path absolute.
     *
     * ```kotlin
     * UriPath.parse("items").prepend(UriPath.parse("/shop/")).value // "/shop/items"
     * ```
     */
    public fun prepend(path: UriPath): UriPath {
        val joined = join(path.value, value)
        return parse(if (isAbsolute && !joined.startsWith('/')) "/$joined" else joined)
    }

    /**
     * Appends [segment] as one segment of UTF-8 text, escaping slashes and percent signs as data.
     *
     * ```kotlin
     * UriPath.parse("/orders").appendSegment("a/b").value // "/orders/a%2Fb"
     * ```
     *
     * @throws IllegalArgumentException if [segment] is empty or contains an unpaired surrogate.
     */
    public fun appendSegment(segment: String): UriPath = appendSegment(UriBytes.fromUtf8(segment))

    /**
     * Prefixes this path with one segment of UTF-8 text. A rooted path stays rooted.
     *
     * ```kotlin
     * UriPath.parse("/items").prependSegment("my shop").value // "/my%20shop/items"
     * ```
     *
     * @throws IllegalArgumentException if [segment] is empty or contains an unpaired surrogate.
     */
    public fun prependSegment(segment: String): UriPath = prependSegment(UriBytes.fromUtf8(segment))

    /**
     * Appends the bytes of [segment] as one segment, escaping every octet outside the unreserved set.
     *
     * ```kotlin
     * val bytes = UriBytes.of(byteArrayOf(-1, 0))
     * UriPath.parse("/").appendSegment(bytes).value // "/%FF%00"
     * ```
     *
     * @throws IllegalArgumentException if [segment] contains no bytes.
     */
    public fun appendSegment(segment: UriBytes): UriPath = append(encodeSegment(segment))

    /**
     * Prefixes this path with one segment of arbitrary bytes, keeping a rooted path rooted.
     *
     * ```kotlin
     * val bytes = UriBytes.of(byteArrayOf(47, -1))
     * UriPath.parse("/items").prependSegment(bytes).value // "/%2F%FF/items"
     * ```
     *
     * @throws IllegalArgumentException if [segment] contains no bytes.
     */
    public fun prependSegment(segment: UriBytes): UriPath = prepend(encodeSegment(segment))

    /**
     * Adds a leading slash if needed. The empty path becomes the root and dot segments stay literal.
     *
     * ```kotlin
     * UriPath.parse("../orders").toAbsolute().value // "/../orders"
     * ```
     */
    public fun toAbsolute(): UriPath = if (isAbsolute) this else parse("/$value")

    /**
     * Removes all leading slashes. A path consisting only of slashes becomes empty.
     *
     * ```kotlin
     * UriPath.parse("//orders/").toRelative().value // "orders/"
     * ```
     */
    public fun toRelative(): UriPath = parse(value.trimStart('/'))

    /**
     * Adds a trailing slash if needed. The empty path becomes the root.
     *
     * ```kotlin
     * UriPath.parse("/orders").withTrailingSlash().value // "/orders/"
     * ```
     */
    public fun withTrailingSlash(): UriPath = if (hasTrailingSlash) this else parse("$value/")

    /**
     * Removes all trailing slashes while preserving the root of a slash-only path.
     *
     * ```kotlin
     * UriPath.parse("///").withoutTrailingSlash().value // "/"
     * ```
     */
    public fun withoutTrailingSlash(): UriPath =
        parse(value.trimEnd('/').ifEmpty { if (isAbsolute) "/" else "" })

    /**
     * Replaces each run of literal slashes with a single slash, leaving escapes and dot segments intact.
     *
     * ```kotlin
     * UriPath.parse("//a///b/%2f//").collapseSlashes().value // "/a/b/%2f/"
     * ```
     */
    public fun collapseSlashes(): UriPath = parse(value, RepeatedPathSlashes.Collapse)

    /**
     * Removes literal `.` and `..` segments from a rooted path. A `..` can consume an empty segment.
     * Percent escapes stay intact and the empty path is unchanged.
     *
     * ```kotlin
     * UriPath.parse("/a//../b").removeDotSegments().value // "/a/b"
     * ```
     *
     * @throws IllegalArgumentException if this path is nonempty and rootless.
     */
    public fun removeDotSegments(): UriPath {
        if (isEmpty) return this
        require(isAbsolute) { "Dot segment removal requires a rooted URI path." }

        val parts = segments()
        val output = mutableListOf<String>()
        for ((index, part) in parts.withIndex()) {
            if (part == "." || part == "..") {
                if (part == ".." && output.isNotEmpty()) output.removeAt(output.lastIndex)
                if (index == parts.lastIndex) output.add("")
            } else {
                output.add(part)
            }
        }
        return parse("/" + output.joinToString("/"))
    }

    /**
     * Returns the immediate lexical parent, counting a trailing empty segment.
     * The root, the empty path and a single rootless segment have no parent.
     *
     * ```kotlin
     * UriPath.parse("/orders/").parent()?.value // "/orders"
     * ```
     */
    public fun parent(): UriPath? {
        if (isEmpty || isRoot) return null
        val boundary = value.lastIndexOf('/')
        return when {
            boundary < 0  -> null
            boundary == 0 -> parse("/")
            else          -> parse(value.substring(0, boundary))
        }
    }

    /**
     * Returns whether this path is the immediate lexical parent of [path], including empty segments.
     *
     * ```kotlin
     * UriPath.parse("/a/").isParentOf(UriPath.parse("/a//b")) // true
     * ```
     */
    public fun isParentOf(path: UriPath): Boolean = path.parent() == this

    /**
     * Returns whether [path] is the immediate lexical parent of this path.
     *
     * ```kotlin
     * UriPath.parse("/orders/items").isChildOf(UriPath.parse("/orders")) // true
     * ```
     */
    public fun isChildOf(path: UriPath): Boolean = path.isParentOf(this)

    /**
     * Returns whether this path occurs in the chain of [parent] values of [path].
     * Raw segment boundaries matter and a path is never its own ancestor.
     *
     * ```kotlin
     * UriPath.parse("/orders/").isAncestorOf(UriPath.parse("/orders/items")) // false
     * ```
     */
    public fun isAncestorOf(path: UriPath): Boolean {
        if (isEmpty || value.length >= path.value.length) return false
        if (isRoot) return path.isAbsolute
        return path.value.startsWith(value) && path.value[value.length] == '/'
    }

    /**
     * Returns whether [path] is a strict lexical ancestor of this path.
     *
     * ```kotlin
     * UriPath.parse("/orders/items/1").isDescendantOf(UriPath.parse("/orders")) // true
     * ```
     */
    public fun isDescendantOf(path: UriPath): Boolean = path.isAncestorOf(this)

    /**
     * Compares raw path spellings, including the case of percent escapes.
     *
     * ```kotlin
     * UriPath.parse("/%2f") == UriPath.parse("/%2F") // false
     * ```
     */
    override fun equals(other: Any?): Boolean = other is UriPath && value == other.value

    /**
     * Computes the hash from the same raw spelling used by [equals].
     *
     * ```kotlin
     * UriPath.parse("/a").hashCode() == UriPath.fromSegments(listOf("a"), true).hashCode() // true
     * ```
     */
    override fun hashCode(): Int = value.hashCode()

    /**
     * Returns the raw path exactly as stored in [value].
     *
     * ```kotlin
     * UriPath.parse("/a/%2f/").toString() // "/a/%2f/"
     * ```
     */
    override fun toString(): String = value

    public companion object {

        /**
         * Validates [raw] as a standalone path, preserving escapes and literal dots.
         * The [slashes] policy applies only during this call.
         *
         * ```kotlin
         * UriPath.parse("//orders/%2f", RepeatedPathSlashes.Collapse).value // "/orders/%2f"
         * ```
         *
         * @throws IllegalArgumentException if [raw] contains a malformed escape or an invalid path
         *     character.
         */
        public fun parse(
            raw: String,
            slashes: RepeatedPathSlashes = RepeatedPathSlashes.Preserve,
        ): UriPath {
            RawSyntax.validate(raw, RawSyntax.PATH)
            val path = if (slashes == RepeatedPathSlashes.Collapse) raw.replace(Regex("/{2,}"), "/") else raw
            return UriPath(path)
        }

        /**
         * Joins raw [segments] with literal slashes and adds a leading slash when [absolute] is true.
         * An empty list represents the empty path. Use one empty segment for the root.
         *
         * ```kotlin
         * UriPath.fromSegments(listOf("api", "a%2Fb", ""), absolute = true).value // "/api/a%2Fb/"
         * ```
         *
         * @throws IllegalArgumentException if a segment contains a slash or invalid raw syntax, a rooted
         *     path has no segments, or a rootless path starts with an empty segment.
         */
        public fun fromSegments(segments: List<String>, absolute: Boolean = false): UriPath {
            val snapshot = segments.toList()
            require(snapshot.none { '/' in it }) { "Raw path segments cannot contain literal slashes." }
            require(!(absolute && snapshot.isEmpty()) && !(!absolute && snapshot.firstOrNull() == "")) {
                "Segment list has no exact representation in the requested form."
            }
            return parse((if (absolute) "/" else "") + snapshot.joinToString("/"))
        }

        /**
         * Rejects empty data because joining an empty path would add no segment.
         * Escaping the bytes keeps a slash inside the segment.
         */
        private fun encodeSegment(segment: UriBytes): String {
            require(segment.size > 0) { "Segment data must be nonempty." }
            return RawSyntax.encode(segment.toByteArray())
        }

        /**
         * Shares exactly one slash at the boundary of two nonempty paths. Extra slashes on either
         * side keep their empty segments. Joining `/a//` and `//b` therefore yields `/a///b`.
         */
        private fun join(left: String, right: String): String = when {
            left.isEmpty() || right.isEmpty()           -> left + right
            left.endsWith('/') && right.startsWith('/') -> left + right.drop(1)
            left.endsWith('/') || right.startsWith('/') -> left + right
            else                                        -> "$left/$right"
        }
    }
}
