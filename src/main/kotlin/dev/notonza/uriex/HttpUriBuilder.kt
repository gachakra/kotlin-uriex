package dev.notonza.uriex

import dev.notonza.uriex.internal.RawComponents
import dev.notonza.uriex.policy.HttpUriPolicies

/**
 * Collects raw fields for an immutable [HttpUri]. Start with [HttpUri.builder] or [HttpUri.toBuilder].
 * Each setter changes this builder and returns it for chaining. Validation and policy conversion
 * are deferred until [build], so intermediate states may be incomplete.
 *
 * @constructor Starts with empty fields or an existing URI's fields and policies.
 *     Setters replace the builder's own state, leaving previously built values unchanged.
 */
public class HttpUriBuilder internal constructor(
    private var raw:      RawComponents,
    private var settings: HttpUriPolicies,
) {

    /**
     * Sets the scheme without its colon. Use `null` to remove the scheme.
     * An HTTP(S) scheme requires a host by the time [build] is called.
     *
     * ```kotlin
     * val builder = HttpUri.builder().scheme("HTTPS")
     * builder.host("example.com").build().scheme // "HTTPS"
     * ```
     */
    public fun scheme(scheme: String?): HttpUriBuilder = apply {
        raw = raw.copy(scheme = scheme)
    }

    /**
     * Sets the raw user information before `@`. Use `null` to remove it or `""` to keep a bare `@`.
     *
     * ```kotlin
     * val builder = HttpUri.builder().host("example.com")
     * builder.userInfo("").build().value // "//@example.com"
     * ```
     */
    public fun userInfo(userInfo: String?): HttpUriBuilder = apply {
        raw = raw.copy(userInfo = userInfo)
    }

    /**
     * Sets a raw host or clears it with `null`. Changing the host retains the current user
     * information and port. Review both before building a URI for a different destination.
     *
     * ```kotlin
     * HttpUri.builder().path("books").host("example.com").build().value // "//example.com/books"
     * ```
     */
    public fun host(host: String?): HttpUriBuilder = apply {
        raw = raw.copy(host = host)
    }

    /**
     * Stores [port] in decimal form or removes the field with `null`.
     * [build] rejects negative ports and ports without a host.
     *
     * ```kotlin
     * HttpUri.builder().host("example.com").port(443).build().rawPort // "443"
     * ```
     */
    public fun port(port: Int?): HttpUriBuilder = rawPort(port?.toString())

    /**
     * Stores the port spelling, including leading zeroes. Use `""` for an empty port or `null`
     * to remove it. At [build] the digits must fit a nonnegative [Int].
     *
     * ```kotlin
     * val builder = HttpUri.builder().host("example.com")
     * builder.rawPort("08443").build().value // "//example.com:08443"
     * ```
     */
    public fun rawPort(port: String?): HttpUriBuilder = apply {
        raw = raw.copy(port = port)
    }

    /**
     * Sets the raw path or clears it with `""`. With a host, [build] applies the configured
     * policy to a nonempty relative path.
     *
     * ```kotlin
     * HttpUri.builder().host("example.com").path("a/../b").build().path // "/a/../b"
     * ```
     */
    public fun path(path: String): HttpUriBuilder = apply {
        raw = raw.copy(path = path)
    }

    /**
     * Uses the raw spelling of [path]. [build] checks that it fits the enclosing URI.
     *
     * ```kotlin
     * val path = UriPath.parse("/orders").appendSegment("a/b")
     * HttpUri.builder().path(path).build().value // "/orders/a%2Fb"
     * ```
     */
    public fun path(path: UriPath): HttpUriBuilder = path(path.value)

    /**
     * Sets the raw query text after `?`. Use `null` to remove the query or `""` to retain the delimiter.
     *
     * ```kotlin
     * val builder = HttpUri.builder().path("/orders")
     * builder.query("").build().value // "/orders?"
     * builder.query(null).build().value // "/orders"
     * ```
     */
    public fun query(query: String?): HttpUriBuilder = apply {
        raw = raw.copy(query = query)
    }

    /**
     * Uses the complete raw [query], preserving the order and spelling of its fields.
     *
     * ```kotlin
     * val query = UriQuery.parse("tag=a").appendData("tag", "b+c")
     * HttpUri.builder().query(query).build().value // "?tag=a&tag=b%2Bc"
     * ```
     */
    public fun query(query: UriQuery): HttpUriBuilder = query(query.value)

    /**
     * Sets the raw fragment text after `#`. Use `null` to remove it or `""` to retain the delimiter.
     *
     * ```kotlin
     * HttpUri.builder().path("/orders").fragment("items").build().value // "/orders#items"
     * ```
     */
    public fun fragment(fragment: String?): HttpUriBuilder = apply {
        raw = raw.copy(fragment = fragment)
    }

    /**
     * Replaces the full set of [policies] for subsequent builds. The stored raw fields stay unchanged.
     *
     * ```kotlin
     * val settings = HttpUriPolicies(schemeAndHostCase = SchemeAndHostCase.LowerCase)
     * val builder = HttpUri.builder().host("Example.COM")
     * builder.policies(settings).build().host // "example.com"
     * ```
     */
    public fun policies(policies: HttpUriPolicies): HttpUriBuilder = apply {
        settings = policies
    }

    /**
     * Validates the combined fields and applies the configured policies to produce an immutable URI.
     * Reusing the builder leaves earlier results unchanged.
     *
     * ```kotlin
     * val builder = HttpUri.builder().path("/orders")
     * val first = builder.build()
     * builder.query("draft").build().value // "/orders?draft"
     * first.value // "/orders"
     * ```
     *
     * @throws IllegalArgumentException if a field is malformed, a port overflows, component roles change
     *     or the path policy rejects the combination.
     */
    public fun build(): HttpUri = HttpUri.construct(raw, settings)
}
