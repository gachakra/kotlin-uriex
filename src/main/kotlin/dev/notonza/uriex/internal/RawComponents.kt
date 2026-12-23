package dev.notonza.uriex.internal

/** Internal candidate tuple; only checked construction can establish a valid HttpUri. */
internal data class RawComponents(
    val scheme:   String? = null,
    val userInfo: String? = null,
    val host:     String? = null,
    val port:     String? = null,
    val path:     String  = "",
    val query:    String? = null,
    val fragment: String? = null,
) {

    fun render(path: String = this.path, authorityPrefix: Boolean = true): String = buildString {
        scheme?.let { append(it).append(':') }
        host?.let {
            if (authorityPrefix) append("//")
            userInfo?.let { append(it).append('@') }
            append(it)
            port?.let { append(':').append(it) }
        }
        append(path)
        query?.let { append('?').append(it) }
        fragment?.let { append('#').append(it) }
    }

    /** A valid rendering alone is insufficient: each intended role must survive parsing. */
    fun checked(): RawComponents {
        require(HttpUriParser.parse(render()) == this) {
            "URI components do not preserve their intended structure."
        }
        return this
    }
}
