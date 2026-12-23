package dev.notonza.uriex

import dev.notonza.uriex.internal.RawSyntax
import dev.notonza.uriex.policy.RepeatedPathSlashes

/** An immutable standalone raw URI path, independent of its enclosing reference. */
public class UriPath private constructor(public val value: String) {

    public val isEmpty:    Boolean get() = value.isEmpty()
    public val isRoot:     Boolean get() = value == "/"
    public val isAbsolute: Boolean get() = value.startsWith('/')
    public val isRelative: Boolean get() = !isEmpty && !isAbsolute

    public val hasLeadingSlash:  Boolean get() = isAbsolute
    public val hasTrailingSlash: Boolean get() = value.endsWith('/')

    /** Excludes the root delimiter; preserves every remaining empty segment. */
    public fun segments(): List<String> =
        if (isEmpty) emptyList() else value.removePrefix("/").split('/')

    public fun decodedByteSegments(): List<UriBytes> = segments().map(UriBytes::decoded)
    public fun decodedSegments(): List<String> = decodedByteSegments().map(UriBytes::utf8)

    public fun append(path: String): UriPath = append(parse(path))
    public fun append(path: UriPath): UriPath = parse(join(value, path.value))
    public fun prepend(path: String): UriPath = prepend(parse(path))
    public fun prepend(path: UriPath): UriPath {
        val joined = join(path.value, value)
        return parse(if (isAbsolute && !joined.startsWith('/')) "/$joined" else joined)
    }

    public fun appendSegment(segment: String): UriPath = appendSegment(UriBytes.fromUtf8(segment))
    public fun prependSegment(segment: String): UriPath = prependSegment(UriBytes.fromUtf8(segment))
    public fun appendSegment(segment: UriBytes): UriPath = append(encodeSegment(segment))
    public fun prependSegment(segment: UriBytes): UriPath = prepend(encodeSegment(segment))

    public fun toAbsolute(): UriPath = if (isAbsolute) this else parse("/$value")
    public fun toRelative(): UriPath = parse(value.trimStart('/'))
    public fun withTrailingSlash(): UriPath = if (hasTrailingSlash) this else parse("$value/")
    public fun withoutTrailingSlash(): UriPath =
        parse(value.trimEnd('/').ifEmpty { if (isAbsolute) "/" else "" })

    public fun collapseSlashes(): UriPath = parse(value, RepeatedPathSlashes.Collapse)

    /** Remove literal dot segments from rooted paths; do not decode or collapse slashes. */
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

    /** Strict lexical parent; trailing empty segments participate in the hierarchy. */
    public fun parent(): UriPath? {
        if (isEmpty || isRoot) return null
        val boundary = value.lastIndexOf('/')
        return when {
            boundary < 0  -> null
            boundary == 0 -> parse("/")
            else          -> parse(value.substring(0, boundary))
        }
    }

    public fun isParentOf(path: UriPath): Boolean = path.parent() == this
    public fun isChildOf(path: UriPath): Boolean = path.isParentOf(this)

    /** Strict lexical ancestor; a raw prefix must end at a segment boundary. */
    public fun isAncestorOf(path: UriPath): Boolean {
        if (isEmpty || value.length >= path.value.length) return false
        if (isRoot) return path.isAbsolute
        return path.value.startsWith(value) && path.value[value.length] == '/'
    }

    public fun isDescendantOf(path: UriPath): Boolean = path.isAncestorOf(this)

    override fun equals(other: Any?): Boolean = other is UriPath && value == other.value
    override fun hashCode(): Int = value.hashCode()
    override fun toString(): String = value

    public companion object {

        public fun parse(
            raw: String,
            slashes: RepeatedPathSlashes = RepeatedPathSlashes.Preserve,
        ): UriPath {
            RawSyntax.validate(raw, RawSyntax.PATH)
            val path = if (slashes == RepeatedPathSlashes.Collapse) raw.replace(Regex("/{2,}"), "/") else raw
            return UriPath(path)
        }

        public fun fromSegments(segments: List<String>, absolute: Boolean = false): UriPath {
            val snapshot = segments.toList()
            require(snapshot.none { '/' in it }) { "Raw path segments cannot contain literal slashes." }
            require(!(absolute && snapshot.isEmpty()) && !(!absolute && snapshot.firstOrNull() == "")) {
                "Segment list has no exact representation in the requested form."
            }
            return parse((if (absolute) "/" else "") + snapshot.joinToString("/"))
        }

        private fun encodeSegment(segment: UriBytes): String {
            require(segment.size > 0) { "Segment data must be nonempty." }
            return RawSyntax.encode(segment.toByteArray())
        }

        private fun join(left: String, right: String): String = when {
            left.isEmpty() || right.isEmpty()           -> left + right
            left.endsWith('/') && right.startsWith('/') -> left + right.drop(1)
            left.endsWith('/') || right.startsWith('/') -> left + right
            else                                        -> "$left/$right"
        }
    }
}
