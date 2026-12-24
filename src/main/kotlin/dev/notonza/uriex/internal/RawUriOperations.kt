package dev.notonza.uriex.internal

import dev.notonza.uriex.UriPath
import dev.notonza.uriex.option.UriSlash

/**
 * Operates on checked raw components. The caller validates new component combinations
 * and applies the receiver's policies. [represent] produces display text only.
 */
internal object RawUriOperations {

    /**
     * Normalizes case and escapes, strips port padding and omits empty or scheme-default ports.
     * Percent normalization precedes dot removal on rooted paths, so `/a/%2e%2e/b` becomes `/b`.
     * Rootless paths keep their dot segments. An explicit scheme turns an empty path into `/`.
     */
    fun normalize(raw: RawComponents): RawComponents {

        val scheme = raw.scheme?.lowercase()
        val host = raw.host?.let { RawSyntax.lowerHost(RawSyntax.normalizePercentEncoding(it)) }
        val port = raw.port?.takeIf { it.isNotEmpty() }?.trimStart('0')?.ifEmpty { "0" }
        val defaultPort = when (scheme) {
            "http"  -> "80"
            "https" -> "443"
            else    -> null
        }

        val normalizedPath = RawSyntax.normalizePercentEncoding(raw.path)
        val path = when {
            normalizedPath.isEmpty() && scheme != null -> "/"
            normalizedPath.startsWith('/')             -> removeDots(normalizedPath)
            else                                       -> normalizedPath
        }

        return RawComponents(
            scheme   = scheme,
            userInfo = raw.userInfo?.let(RawSyntax::normalizePercentEncoding),
            host     = host,
            port     = port?.takeUnless { it == defaultPort },
            path     = path,
            query    = raw.query?.let(RawSyntax::normalizePercentEncoding),
            fragment = raw.fragment?.let(RawSyntax::normalizePercentEncoding),
        )
    }

    /**
     * Resolves raw fields against an absolute [base] under RFC 3986 section 5.2.
     * An explicit authority replaces the whole authority. With no scheme, authority or path,
     * the reference inherits the base query only when its own query is absent. A bare `?`
     * therefore clears the old query text. The fragment always comes from [reference].
     *
     * @throws IllegalArgumentException if [base] lacks a scheme or host.
     */
    fun resolve(base: RawComponents, reference: RawComponents): RawComponents {
        require(base.scheme != null && base.host != null) { "URI resolution requires an absolute HTTP URI base." }
        if (reference.scheme != null) return reference.copy(path = removeDots(reference.path))
        if (reference.host != null) {
            return reference.copy(scheme = base.scheme, path = removeDots(reference.path))
        }
        if (reference.path.isEmpty()) {
            return base.copy(query = reference.query ?: base.query, fragment = reference.fragment)
        }
        val path = if (reference.path.startsWith('/')) reference.path else {
            val prefix = if (base.path.isEmpty()) "/" else base.path.substring(0, base.path.lastIndexOf('/') + 1)
            prefix + reference.path
        }
        return base.copy(path = removeDots(path), query = reference.query, fragment = reference.fragment)
    }

    /** Keeps an empty path empty and removes literal dot segments from a rooted path. */
    private fun removeDots(path: String): String =
        if (path.isEmpty()) path else UriPath.parse(path).removeDotSegments().value

    /**
     * Decides which slash changes apply from the original authority and path.
     * A scheme requires the authority prefix. A host requires a slash before path content.
     * For an authority with a slash-only path, removing the trailing slash clears the whole run.
     * The result is display text and may parse differently from the original URI.
     *
     * @throws IllegalArgumentException if the same slash is requested in [with] and [without].
     */
    fun represent(raw: RawComponents, with: Set<UriSlash>, without: Set<UriSlash>): String {
        require(with.intersect(without).isEmpty()) { "Conflicting URI slash options." }
        val authority = raw.host != null
        val prefix = raw.scheme != null || UriSlash.AuthorityPrefix !in without
        var path = raw.path
        if (authority && path.all { it == '/' }) {
            if (UriSlash.Trailing in without) {
                path = ""
            } else if (path.isEmpty() && (UriSlash.Leading in with || UriSlash.Trailing in with)) {
                path = "/"
            }
        } else if (path.isNotEmpty() && path != "/") {
            if (!authority) {
                if (UriSlash.Leading in without) path = path.trimStart('/')
                else if (UriSlash.Leading in with && !path.startsWith('/')) path = "/$path"
            }
            if (UriSlash.Trailing in without) path = path.trimEnd('/')
            else if (UriSlash.Trailing in with && !path.endsWith('/')) path += "/"
        }
        return raw.render(path = path, authorityPrefix = prefix)
    }
}
