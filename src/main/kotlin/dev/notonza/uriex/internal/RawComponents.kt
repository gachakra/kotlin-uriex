package dev.notonza.uriex.internal

/**
 * Carries seven raw fields through parsing, editing and projection.
 * A builder can temporarily hold an incomplete combination. The path always has a string
 * value, while `null` marks an absent optional field. [checked] verifies the combined roles.
 */
internal data class RawComponents(
    val scheme:   String? = null,
    val userInfo: String? = null,
    val host:     String? = null,
    val port:     String? = null,
    val path:     String  = "",
    val query:    String? = null,
    val fragment: String? = null,
) {

    /**
     * Writes delimiters for present fields, including empty ones. User information and port
     * appear only when a host is present. [checked] catches any resulting field loss.
     * The [path] and [authorityPrefix] overrides support temporary display changes. Rendering alone
     * does not validate this candidate.
     */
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

    /**
     * Renders and reparses the candidate, requiring all seven raw fields to survive unchanged.
     * For example, a hostless path of `//shop` parses as an authority, so checking syntax alone
     * would lose the intended path. Numeric port bounds are checked when building the final URI.
     *
     * @throws IllegalArgumentException if parsing fails or a field changes its role or spelling.
     */
    fun checked(): RawComponents {
        require(HttpUriParser.parse(render()) == this) {
            "URI components do not preserve their intended structure."
        }
        return this
    }
}
