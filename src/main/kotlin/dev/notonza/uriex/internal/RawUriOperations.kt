package dev.notonza.uriex.internal

import dev.notonza.uriex.UriPath
import dev.notonza.uriex.option.UriSlash

/** Operations on checked tuples; callers check resulting roles and retain instance policies. */
internal object RawUriOperations {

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

    /** RFC 3986 section 5.2: resolve reference fields before applying maintained policies. */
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

    private fun removeDots(path: String): String =
        if (path.isEmpty()) path else UriPath.parse(path).removeDotSegments().value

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
