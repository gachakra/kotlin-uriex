package dev.notonza.uriex.internal

/**
 * Parses ASCII HTTP(S) URIs and scheme-less references without decoding or network access.
 * Host validation covers syntax only. Callers decide which destinations they trust.
 */
internal object HttpUriParser {

    /**
     * Separates the fragment and query before looking for a scheme or authority.
     * A `?` after `#` belongs to the fragment. A colon after the first path slash stays in the path.
     * Keeps empty fields distinct from absent ones, including an empty port after a bare colon.
     * The parser checks port digits here. Completed URIs also require the number to fit an `Int`.
     *
     * @throws IllegalArgumentException for invalid fields, unsupported schemes or a missing host
     *     in an authority.
     */
    fun parse(raw: String): RawComponents {

        val hash = raw.indexOf('#')
        val beforeFragment = if (hash < 0) raw else raw.substring(0, hash)
        val fragment = if (hash < 0) null else raw.substring(hash + 1)
        val question = beforeFragment.indexOf('?')
        val hierarchy = if (question < 0) beforeFragment else beforeFragment.substring(0, question)
        val query = if (question < 0) null else beforeFragment.substring(question + 1)

        fragment?.let { RawSyntax.validate(it, RawSyntax.QUERY) }
        query?.let { RawSyntax.validate(it, RawSyntax.QUERY) }

        val colon = hierarchy.indexOf(':')
        val slash = hierarchy.indexOf('/')
        val scheme = if (colon >= 0 && (slash < 0 || colon < slash)) hierarchy.substring(0, colon) else null
        if (scheme != null) {
            require(scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)) {
                "Only HTTP and HTTPS schemes are supported."
            }
            // Unicode case folding must not admit a non-ASCII scheme.
            require(scheme.all { it in 'a'..'z' || it in 'A'..'Z' }) { "Invalid URI scheme." }
        }
        val remainder = if (scheme == null) hierarchy else hierarchy.substring(colon + 1)

        if (!remainder.startsWith("//")) {
            require(scheme == null) { "An absolute HTTP URI requires an authority." }
            RawSyntax.validate(remainder, RawSyntax.PATH)
            return RawComponents(path = remainder, query = query, fragment = fragment)
        }

        val end = remainder.indexOf('/', startIndex = 2).let { if (it < 0) remainder.length else it }
        val authority = remainder.substring(2, end)
        val path = remainder.substring(end)
        RawSyntax.validate(path, RawSyntax.PATH)

        val at = authority.indexOf('@')
        val userInfo = if (at < 0) null else authority.substring(0, at)
        userInfo?.let { RawSyntax.validate(it, RawSyntax.USER_INFO) }
        val hostAndPort = if (at < 0) authority else authority.substring(at + 1)

        val host: String
        val port: String?
        if (hostAndPort.startsWith('[')) {
            val close = hostAndPort.indexOf(']')
            require(close > 0) { "Invalid IP literal." }
            host = hostAndPort.substring(0, close + 1)
            val tail = hostAndPort.substring(close + 1)
            require(tail.isEmpty() || tail.startsWith(':')) { "Invalid IP literal suffix." }
            port = if (tail.isEmpty()) null else tail.substring(1)
            validateLiteral(host.substring(1, host.length - 1))
        } else {
            val separator = hostAndPort.indexOf(':')
            host = if (separator < 0) hostAndPort else hostAndPort.substring(0, separator)
            port = if (separator < 0) null else hostAndPort.substring(separator + 1)
            RawSyntax.validate(host, RawSyntax.REG_NAME)
        }
        require(host.isNotEmpty()) { "An HTTP authority requires a nonempty host." }
        require(port == null || port.all { it in '0'..'9' }) { "Invalid raw URI port." }

        return RawComponents(scheme, userInfo, host, port, path, query, fragment)
    }

    /**
     * Checks the text inside host brackets. IPvFuture uses a hexadecimal version and a nonempty
     * address after the dot. All other bracketed hosts must satisfy the IPv6 grammar.
     */
    private fun validateLiteral(literal: String) {
        if (literal.startsWith('v', ignoreCase = true)) {
            val dot = literal.indexOf('.')
            require(dot > 1 && literal.substring(1, dot).all(::isHex) &&
                dot < literal.lastIndex && literal.substring(dot + 1).all { it in RawSyntax.USER_INFO }) {
                "Invalid IPvFuture literal."
            }
            return
        }
        require(isIpv6(literal)) { "Invalid IPv6 literal." }
    }

    /** Limits IPvFuture version digits to the ASCII hexadecimal alphabet. */
    private fun isHex(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

    /**
     * Counts 16-bit groups on both sides of at most one `::`.
     * Compression must stand for at least one group. A final dotted IPv4 address occupies two.
     */
    private fun isIpv6(value: String): Boolean {
        val compression = value.indexOf("::")
        if (compression >= 0 && value.indexOf("::", compression + 2) >= 0) return false

        val left = if (compression < 0) value else value.substring(0, compression)
        val right = if (compression < 0) "" else value.substring(compression + 2)
        val groups = (if (left.isEmpty()) emptyList() else left.split(':')) +
            (if (right.isEmpty()) emptyList() else right.split(':'))
        var count = 0
        for ((index, group) in groups.withIndex()) {
            if ('.' in group) {
                if (index != groups.lastIndex || !value.endsWith(group) || !isIpv4(group)) return false
                count += 2
            } else {
                if (group.length !in 1..4 || !group.all(::isHex)) return false
                count++
            }
        }
        return if (compression < 0) count == 8 else count < 8
    }

    /**
     * Checks the embedded IPv4 suffix of an IPv6 literal. Each decimal octet must fit 0 through 255
     * and only zero itself may start with a zero.
     */
    private fun isIpv4(value: String): Boolean {
        val octets = value.split('.')
        return octets.size == 4 && octets.all {
            it.length in 1..3 && it.all { c -> c in '0'..'9' } &&
                (it.length == 1 || it[0] != '0') && it.toInt() <= 255
        }
    }
}
