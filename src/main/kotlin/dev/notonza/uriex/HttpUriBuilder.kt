package dev.notonza.uriex

import dev.notonza.uriex.internal.RawComponents
import dev.notonza.uriex.policy.HttpUriPolicies

/** Mutable assembly only. Validation and policy conversion occur when building an immutable URI. */
public class HttpUriBuilder internal constructor(
    private var raw:      RawComponents,
    private var settings: HttpUriPolicies,
) {

    public fun scheme(scheme: String?): HttpUriBuilder = apply {
        raw = raw.copy(scheme = scheme)
    }

    public fun userInfo(userInfo: String?): HttpUriBuilder = apply {
        raw = raw.copy(userInfo = userInfo)
    }

    public fun host(host: String?): HttpUriBuilder = apply {
        raw = raw.copy(host = host)
    }

    public fun port(port: Int?): HttpUriBuilder = rawPort(port?.toString())

    public fun rawPort(port: String?): HttpUriBuilder = apply {
        raw = raw.copy(port = port)
    }

    public fun path(path: String): HttpUriBuilder = apply {
        raw = raw.copy(path = path)
    }

    public fun path(path: UriPath): HttpUriBuilder = path(path.value)

    public fun query(query: String?): HttpUriBuilder = apply {
        raw = raw.copy(query = query)
    }

    public fun query(query: UriQuery): HttpUriBuilder = query(query.value)

    public fun fragment(fragment: String?): HttpUriBuilder = apply {
        raw = raw.copy(fragment = fragment)
    }

    public fun policies(policies: HttpUriPolicies): HttpUriBuilder = apply {
        settings = policies
    }

    public fun build(): HttpUri = HttpUri.construct(raw, settings)
}
