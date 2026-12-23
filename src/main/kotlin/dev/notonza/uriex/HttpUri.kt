package dev.notonza.uriex

import dev.notonza.uriex.component.HttpUriComponent
import dev.notonza.uriex.composition.HttpUriComposition
import dev.notonza.uriex.internal.HttpUriParser
import dev.notonza.uriex.internal.RawComponents
import dev.notonza.uriex.internal.RawSyntax
import dev.notonza.uriex.internal.RawUriOperations
import dev.notonza.uriex.option.TrailingSlashComparison
import dev.notonza.uriex.option.UriSlash
import dev.notonza.uriex.policy.HttpUriPolicies
import dev.notonza.uriex.policy.RepeatedPathSlashes
import dev.notonza.uriex.policy.SchemeAndHostCase
import dev.notonza.uriex.policy.WhenRelativePathWithHost

/**
 * Immutable HTTP(S) URI or scheme-less reference. Components are raw, not decoded.
 * Syntax validity does not certify DNS, a reachable destination or authorization.
 */
public class HttpUri private constructor(
    private val raw:     RawComponents,
    public val policies: HttpUriPolicies,
) {

    init {
        require(raw.port.isNullOrEmpty() || raw.port.toIntOrNull() != null) {
            "URI port exceeds the supported integer range."
        }
    }

    public val value: String get() = raw.render()

    public val scheme:   String? get() = raw.scheme
    public val userInfo: String? get() = raw.userInfo
    public val host:     String? get() = raw.host
    public val rawPort:  String? get() = raw.port
    public val path:     String  get() = raw.path
    public val query:    String? get() = raw.query
    public val fragment: String? get() = raw.fragment

    /** Explicit numeric port; absent and present-empty fields have no numeric value. */
    public val port: Int? get() = rawPort?.takeIf { it.isNotEmpty() }?.toInt()

    /** Explicit numeric port, otherwise the default of an explicit HTTP(S) scheme. */
    public val effectivePort: Int? get() = port ?: when {
        isHttp  -> 80
        isHttps -> 443
        else    -> null
    }

    public val uriPath:  UriPath   get() = UriPath.parse(path)
    public val uriQuery: UriQuery? get() = query?.let(UriQuery::parse)

    public val hasScheme:   Boolean get() = scheme != null
    public val hasUserInfo: Boolean get() = userInfo != null
    public val hasHost:     Boolean get() = host != null
    public val hasPort:     Boolean get() = rawPort != null
    public val hasPath:     Boolean get() = path.isNotEmpty()
    public val hasQuery:    Boolean get() = query != null
    public val hasFragment: Boolean get() = fragment != null

    public val hasLeadingSlash:  Boolean get() = path.startsWith('/')
    public val hasTrailingSlash: Boolean get() = path.endsWith('/')

    public val isEmpty:    Boolean get() = raw == RawComponents()
    public val isAbsolute: Boolean get() = hasScheme
    public val isHttp:     Boolean get() = scheme.equals("http", ignoreCase = true)
    public val isHttps:    Boolean get() = scheme.equals("https", ignoreCase = true)

    /**
     * Selection preserves raw absence, while an omitted key is unselected.
     * [HttpUriComponent.Port] selects [rawPort], not the numeric [port].
     */
    public fun component(component: HttpUriComponent): String? = raw.component(component)

    public fun components(): Map<HttpUriComponent, String?> =
        componentsOnly(HttpUriComponent.entries.toSet())

    public fun componentsOnly(vararg components: HttpUriComponent): Map<HttpUriComponent, String?> =
        componentsOnly(components.toSet())

    public fun componentsOnly(components: Set<HttpUriComponent>): Map<HttpUriComponent, String?> =
        HttpUriComponent.entries.filter { it in components }.associateWith(::component)

    public fun componentsExcept(vararg components: HttpUriComponent): Map<HttpUriComponent, String?> =
        componentsExcept(components.toSet())

    public fun componentsExcept(components: Set<HttpUriComponent>): Map<HttpUriComponent, String?> =
        componentsOnly(HttpUriComponent.entries.toSet() - components)

    public fun toBuilder(): HttpUriBuilder = HttpUriBuilder(raw, policies)

    /** Replace the complete policy set; copy the existing settings for partial updates. */
    public fun withPolicies(policies: HttpUriPolicies): HttpUri = finish(raw, policies)

    public fun withScheme(scheme: String?): HttpUri = construct(raw.copy(scheme = scheme), policies)
    public fun withUserInfo(userInfo: String?): HttpUri = construct(raw.copy(userInfo = userInfo), policies)
    public fun withHost(host: String?): HttpUri = construct(raw.copy(host = host), policies)

    /** Replace with canonical decimal spelling; null removes the field. */
    public fun withPort(port: Int?): HttpUri = withRawPort(port?.toString())
    public fun withRawPort(port: String?): HttpUri = construct(raw.copy(port = port), policies)

    public fun withPath(path: String): HttpUri = construct(raw.copy(path = path), policies)
    public fun withPath(path: UriPath): HttpUri = withPath(path.value)
    public fun withQuery(query: String?): HttpUri = construct(raw.copy(query = query), policies)
    public fun withQuery(query: UriQuery): HttpUri = withQuery(query.value)
    public fun withFragment(fragment: String?): HttpUri = construct(raw.copy(fragment = fragment), policies)

    public fun replace(component: HttpUriComponent, value: String?): HttpUri =
        construct(raw.replace(component, value), policies)

    /** Invoke the transformation once; the result must retain the component's role. */
    public fun transform(component: HttpUriComponent, transformer: (String?) -> String?): HttpUri =
        replace(component, transformer(this.component(component)))

    public fun replaceFrom(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        replaceFrom(donor, components.toSet())

    public fun replaceFrom(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        transfer(donor, components, presentOnly = false)

    public fun replaceFromExcept(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        replaceFromExcept(donor, components.toSet())

    public fun replaceFromExcept(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        replaceFrom(donor, HttpUriComponent.entries.toSet() - components)

    /**
     * Transfer present donor fields. Changing the host may retain receiver userinfo and port.
     * This is structural composition, not a safe cross-origin credential transfer.
     */
    public fun overlay(donor: HttpUri): HttpUri = overlayOnly(donor, HttpUriComponent.entries.toSet())

    public fun overlayOnly(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        overlayOnly(donor, components.toSet())

    public fun overlayOnly(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        transfer(donor, components, presentOnly = true)

    public fun overlayExcept(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        overlayExcept(donor, components.toSet())

    public fun overlayExcept(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        overlayOnly(donor, HttpUriComponent.entries.toSet() - components)

    private fun transfer(donor: HttpUri, selection: Set<HttpUriComponent>, presentOnly: Boolean): HttpUri {
        var candidate = raw
        for (component in HttpUriComponent.entries) {
            if (component !in selection) continue
            val value = donor.component(component)
            if (presentOnly && (value == null || (component == HttpUriComponent.Path && value.isEmpty()))) continue
            candidate = candidate.replace(component, value)
        }
        return construct(candidate, policies)
    }

    /** Exact projection. No conditional rooting or implicit transformation. */
    public fun compose(composition: HttpUriComposition): HttpUri {
        val selection = composition.components
        var projected = RawComponents()
        for (component in HttpUriComponent.entries) {
            if (component in selection) projected = projected.replace(component, this.component(component))
        }
        projected.checked()
        require(maintain(projected, policies) == projected) { "Composition violates retained URI policies." }
        return HttpUri(projected, policies)
    }

    /**
     * Render transient slash options. The returned string need not itself be an equivalent URI.
     * All applicability decisions use the original structure.
     */
    public fun value(
        with:    Set<UriSlash> = emptySet(),
        without: Set<UriSlash> = emptySet(),
    ): String = RawUriOperations.represent(raw, with, without)

    /**
     * Explicit HTTP URI normalization, independent of maintained policies.
     * @throws IllegalArgumentException if the normalized result cannot preserve component roles,
     * for example when dot removal leaves a hostless path beginning with "//".
     */
    public fun normalize(): HttpUri = finish(RawUriOperations.normalize(raw), policies)

    /** Resolve against this absolute base, retaining the receiver's policies. */
    public fun resolve(reference: HttpUri): HttpUri =
        finish(RawUriOperations.resolve(raw, reference.raw), policies)

    /** Resolve this reference against an absolute base, retaining this reference's policies. */
    public fun resolveAgainst(base: HttpUri): HttpUri =
        finish(RawUriOperations.resolve(base.raw, raw), policies)

    public fun equalsOnly(other: HttpUri, vararg components: HttpUriComponent): Boolean =
        equalsOnly(other, components.toSet())

    public fun equalsOnly(other: HttpUri, components: Set<HttpUriComponent>): Boolean =
        components.all { component(it) == other.component(it) }

    public fun equalsExcept(other: HttpUri, vararg components: HttpUriComponent): Boolean =
        equalsExcept(other, components.toSet())

    public fun equalsExcept(other: HttpUri, components: Set<HttpUriComponent>): Boolean =
        equalsOnly(other, HttpUriComponent.entries.toSet() - components)

    public fun equalsWith(other: HttpUri, comparison: TrailingSlashComparison): Boolean =
        equalsOnlyWith(other, comparison, HttpUriComponent.entries.toSet())

    public fun equalsOnlyWith(
        other: HttpUri,
        comparison: TrailingSlashComparison,
        vararg components: HttpUriComponent,
    ): Boolean = equalsOnlyWith(other, comparison, components.toSet())

    public fun equalsOnlyWith(
        other: HttpUri,
        comparison: TrailingSlashComparison,
        components: Set<HttpUriComponent>,
    ): Boolean = components.all {
        if (it == HttpUriComponent.Path && comparison == TrailingSlashComparison.Ignore) {
            uriPath.withoutTrailingSlash() == other.uriPath.withoutTrailingSlash()
        } else {
            component(it) == other.component(it)
        }
    }

    public fun equalsExceptWith(
        other: HttpUri,
        comparison: TrailingSlashComparison,
        vararg components: HttpUriComponent,
    ): Boolean = equalsExceptWith(other, comparison, components.toSet())

    public fun equalsExceptWith(
        other: HttpUri,
        comparison: TrailingSlashComparison,
        components: Set<HttpUriComponent>,
    ): Boolean = equalsOnlyWith(other, comparison, HttpUriComponent.entries.toSet() - components)

    public fun equalsIncludingPolicies(other: HttpUri): Boolean = this == other && policies == other.policies

    override fun equals(other: Any?): Boolean = other is HttpUri && raw == other.raw
    override fun hashCode(): Int = raw.hashCode()

    /** Full raw URI, including userinfo, query and fragment. Not a redacted logging view. */
    override fun toString(): String = value

    public companion object {

        public fun parse(raw: String, policies: HttpUriPolicies = HttpUriPolicies()): HttpUri =
            finish(HttpUriParser.parse(raw), policies)

        public fun fromComponents(
            scheme:   String? = null,
            userInfo: String? = null,
            host:     String? = null,
            rawPort:  String? = null,
            path:     String  = "",
            query:    String? = null,
            fragment: String? = null,
            policies: HttpUriPolicies = HttpUriPolicies(),
        ): HttpUri = construct(RawComponents(scheme, userInfo, host, rawPort, path, query, fragment), policies)

        public fun builder(policies: HttpUriPolicies = HttpUriPolicies()): HttpUriBuilder =
            HttpUriBuilder(RawComponents(), policies)

        public fun fromComponents(
            scheme:   String? = null,
            userInfo: String? = null,
            host:     String? = null,
            rawPort:  String? = null,
            path:     UriPath,
            query:    String? = null,
            fragment: String? = null,
            policies: HttpUriPolicies = HttpUriPolicies(),
        ): HttpUri = fromComponents(scheme, userInfo, host, rawPort, path.value, query, fragment, policies)

        public fun fromComponents(
            scheme:   String? = null,
            userInfo: String? = null,
            host:     String? = null,
            rawPort:  String? = null,
            path:     String  = "",
            query:    UriQuery,
            fragment: String? = null,
            policies: HttpUriPolicies = HttpUriPolicies(),
        ): HttpUri = fromComponents(scheme, userInfo, host, rawPort, path, query.value, fragment, policies)

        public fun fromComponents(
            scheme:   String? = null,
            userInfo: String? = null,
            host:     String? = null,
            rawPort:  String? = null,
            path:     UriPath,
            query:    UriQuery,
            fragment: String? = null,
            policies: HttpUriPolicies = HttpUriPolicies(),
        ): HttpUri = fromComponents(scheme, userInfo, host, rawPort, path.value, query.value, fragment, policies)

        internal fun construct(raw: RawComponents, policies: HttpUriPolicies): HttpUri {

            val needsRoot = !raw.host.isNullOrEmpty() && raw.path.isNotEmpty() && !raw.path.startsWith('/')
            val candidate = (if (needsRoot) raw.copy(path = "/" + raw.path) else raw).checked()
            val intended = if (!needsRoot) candidate else when (policies.whenRelativePathWithHost) {
                WhenRelativePathWithHost.Throw                    ->
                    throw IllegalArgumentException("A host requires an empty or rooted path.")
                WhenRelativePathWithHost.ToAbsolutePreservingDots -> candidate
                WhenRelativePathWithHost.ToAbsoluteRemovingDots   ->
                    candidate.copy(path = UriPath.parse(candidate.path).removeDotSegments().value)
            }
            return finish(intended, policies)
        }

        /** Check before and after maintained policies; never repair or reinterpret a candidate. */
        private fun finish(raw: RawComponents, policies: HttpUriPolicies): HttpUri {
            raw.checked()
            val maintained = maintain(raw, policies)
            if (maintained != raw) maintained.checked()
            return HttpUri(maintained, policies)
        }

        private fun maintain(raw: RawComponents, policies: HttpUriPolicies): RawComponents {
            var result = raw
            if (policies.schemeAndHostCase == SchemeAndHostCase.LowerCase) {
                result = result.copy(scheme = result.scheme?.lowercase(), host = result.host?.let(RawSyntax::lowerHost))
            }
            if (policies.repeatedPathSlashes == RepeatedPathSlashes.Collapse && "//" in result.path) {
                result = result.copy(path = UriPath.parse(result.path, RepeatedPathSlashes.Collapse).value)
            }
            return result
        }
    }
}

private fun RawComponents.component(component: HttpUriComponent): String? = when (component) {
    HttpUriComponent.Scheme   -> scheme
    HttpUriComponent.UserInfo -> userInfo
    HttpUriComponent.Host     -> host
    HttpUriComponent.Port     -> port
    HttpUriComponent.Path     -> path
    HttpUriComponent.Query    -> query
    HttpUriComponent.Fragment -> fragment
}

private fun RawComponents.replace(component: HttpUriComponent, value: String?): RawComponents = when (component) {
    HttpUriComponent.Scheme   -> copy(scheme = value)
    HttpUriComponent.UserInfo -> copy(userInfo = value)
    HttpUriComponent.Host     -> copy(host = value)
    HttpUriComponent.Port     -> copy(port = value)
    HttpUriComponent.Path     -> copy(path = requireNotNull(value) { "URI path requires a string." })
    HttpUriComponent.Query    -> copy(query = value)
    HttpUriComponent.Fragment -> copy(fragment = value)
}
