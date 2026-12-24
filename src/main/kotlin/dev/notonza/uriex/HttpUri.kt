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
 * An immutable HTTP(S) URI or scheme-less reference with seven raw components.
 * Syntax validation does not establish reachability, authorization or resource identity.
 *
 * Optional components use `null` for absence. An empty string retains the delimiter
 * for user information, port, query or fragment. The path is always a string.
 *
 * ```kotlin
 * val uri = HttpUri.parse("https://example.com:/orders?#")
 * uri.hasPort // true
 * uri.rawPort // ""
 * uri.port // null
 * uri.effectivePort // 443
 * ```
 *
 * @property policies the settings retained for subsequent operations.
 * @property value the full raw text, including any sensitive fields.
 * @property scheme the scheme without its colon.
 * @property userInfo the raw user information before `@`.
 * @property host the raw host, including brackets around IP literals.
 * @property rawPort the original digits, an empty string after a bare colon or `null` for no port.
 * @property path the raw path, including leading and trailing slashes.
 * @property query the raw text after `?` and before any fragment.
 * @property fragment the raw text after `#`.
 * @property uriPath the path as a standalone value.
 * @property uriQuery the query as a standalone value, or `null` when absent.
 * @property hasScheme whether a scheme is present.
 * @property hasUserInfo whether the authority includes `@`, even with empty user information.
 * @property hasHost whether an authority with a host is present.
 * @property hasPort whether the port delimiter is present, even without digits.
 * @property hasPath whether the path is nonempty.
 * @property hasQuery whether the query delimiter is present.
 * @property hasFragment whether the fragment delimiter is present.
 * @property hasLeadingSlash whether the path starts with a literal slash.
 * @property hasTrailingSlash whether the path ends with a literal slash.
 * @property isEmpty whether the entire reference is empty.
 * @property isAbsolute whether the URI has an explicit scheme.
 * @property isHttp whether the scheme is HTTP, ignoring case.
 * @property isHttps whether the scheme is HTTPS, ignoring case.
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

    /** The explicit numeric port, or `null` when the field is absent or empty. */
    public val port: Int? get() = rawPort?.takeIf { it.isNotEmpty() }?.toInt()

    /** The numeric port, falling back to 80 for HTTP, 443 for HTTPS or `null` without a scheme. */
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
     * Returns the raw spelling of [component]. Missing optional components yield `null`.
     * [HttpUriComponent.Port] selects [rawPort], including any leading zeroes.
     *
     * ```kotlin
     * val uri = HttpUri.parse("https://example.com:00443/")
     * uri.component(HttpUriComponent.Port) // "00443"
     * ```
     */
    public fun component(component: HttpUriComponent): String? = raw.component(component)

    /**
     * Returns all seven components in declaration order, including absent fields as `null`.
     *
     * ```kotlin
     * val fields = HttpUri.parse("/orders?").components()
     * fields[HttpUriComponent.Query] // ""
     * fields[HttpUriComponent.Fragment] // null
     * ```
     */
    public fun components(): Map<HttpUriComponent, String?> =
        componentsOnly(HttpUriComponent.entries.toSet())

    /**
     * Selects raw fields once each in declaration order. With no arguments the map is empty.
     *
     * ```kotlin
     * val fields = HttpUri.parse("/orders").componentsOnly(HttpUriComponent.Path, HttpUriComponent.Host)
     * fields.keys.toList() // listOf(HttpUriComponent.Host, HttpUriComponent.Path)
     * ```
     */
    public fun componentsOnly(vararg components: HttpUriComponent): Map<HttpUriComponent, String?> =
        componentsOnly(components.toSet())

    /**
     * Returns a snapshot of the selected fields. An absent field has a `null` value,
     * whereas an unselected field has no entry.
     *
     * ```kotlin
     * val fields = HttpUri.parse("/orders").componentsOnly(setOf(HttpUriComponent.Host))
     * fields.containsKey(HttpUriComponent.Host) // true
     * fields.containsKey(HttpUriComponent.Path) // false
     * ```
     */
    public fun componentsOnly(components: Set<HttpUriComponent>): Map<HttpUriComponent, String?> =
        HttpUriComponent.entries.filter { it in components }.associateWith(::component)

    /**
     * Returns all raw fields except those listed. With no arguments all seven remain.
     *
     * ```kotlin
     * val fields = HttpUri.parse("/orders?draft").componentsExcept(HttpUriComponent.Query)
     * fields.containsKey(HttpUriComponent.Query) // false
     * ```
     */
    public fun componentsExcept(vararg components: HttpUriComponent): Map<HttpUriComponent, String?> =
        componentsExcept(components.toSet())

    /**
     * Returns the raw fields outside [components] in declaration order, including absent fields.
     *
     * ```kotlin
     * val omit = setOf(HttpUriComponent.UserInfo, HttpUriComponent.Query)
     * HttpUri.parse("/orders").componentsExcept(omit).size // 5
     * ```
     */
    public fun componentsExcept(components: Set<HttpUriComponent>): Map<HttpUriComponent, String?> =
        componentsOnly(HttpUriComponent.entries.toSet() - components)

    /**
     * Starts an independent mutable builder with this URI's raw fields and policies.
     * Edits take effect on the next [HttpUriBuilder.build] and leave this URI unchanged.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?draft")
     * uri.toBuilder().query(null).build().value // "/orders"
     * uri.value // "/orders?draft"
     * ```
     */
    public fun toBuilder(): HttpUriBuilder = HttpUriBuilder(raw, policies)

    /**
     * Replaces all settings and applies maintained case and slash rules immediately.
     * Use `policies.copy(...)` for partial changes. Previously discarded spelling stays lost.
     *
     * ```kotlin
     * val uri = HttpUri.parse("HTTPS://Example.COM/a//b")
     * val settings = uri.policies.copy(schemeAndHostCase = SchemeAndHostCase.LowerCase)
     * uri.withPolicies(settings).value // "https://example.com/a//b"
     * ```
     */
    public fun withPolicies(policies: HttpUriPolicies): HttpUri = finish(raw, policies)

    /**
     * Sets the HTTP(S) scheme without its colon. Use `null` to remove the scheme.
     *
     * ```kotlin
     * HttpUri.parse("//example.com/a").withScheme("https").value // "https://example.com/a"
     * ```
     *
     * @throws IllegalArgumentException if a supplied scheme is unsupported or has no host.
     */
    public fun withScheme(scheme: String?): HttpUri = construct(raw.copy(scheme = scheme), policies)

    /**
     * Sets raw user information without `@`. An empty string retains the delimiter and `null` removes it.
     *
     * ```kotlin
     * val uri = HttpUri.parse("//example.com")
     * uri.withUserInfo("").value // "//@example.com"
     * uri.withUserInfo(null).value // "//example.com"
     * ```
     *
     * @throws IllegalArgumentException if the field is malformed or supplied without a host.
     */
    public fun withUserInfo(userInfo: String?): HttpUri = construct(raw.copy(userInfo = userInfo), policies)

    /**
     * Sets a raw host, applying the path policy if the current path is relative.
     * Use `null` to remove the host. Existing user information and port stay in place.
     *
     * ```kotlin
     * HttpUri.parse("orders").withHost("example.com").value // "//example.com/orders"
     * ```
     *
     * @throws IllegalArgumentException if the host is invalid, the fields would change roles, the
     *     remaining fields require a host or the path policy rejects the change.
     */
    public fun withHost(host: String?): HttpUri = construct(raw.copy(host = host), policies)

    /**
     * Sets a nonnegative port in canonical decimal form. Use `null` to remove the port.
     * Use [withRawPort] to retain leading zeroes or an empty field.
     *
     * ```kotlin
     * HttpUri.parse("//example.com:00443").withPort(443).value // "//example.com:443"
     * ```
     *
     * @throws IllegalArgumentException if [port] is negative or supplied without a host.
     */
    public fun withPort(port: Int?): HttpUri = withRawPort(port?.toString())

    /**
     * Sets the port exactly as written. An empty string keeps the colon and `null` removes it.
     *
     * ```kotlin
     * val uri = HttpUri.parse("https://example.com")
     * uri.withRawPort("08443").rawPort // "08443"
     * uri.withRawPort("").value // "https://example.com:"
     * ```
     *
     * @throws IllegalArgumentException if the field lacks a host, contains non-decimal characters or
     *     exceeds [Int.MAX_VALUE].
     */
    public fun withRawPort(port: String?): HttpUri = construct(raw.copy(port = port), policies)

    /**
     * Replaces the raw path, preserving escapes. An empty string clears the path.
     * With a host, the retained path policy determines how a relative path is handled.
     *
     * ```kotlin
     * HttpUri.parse("//example.com/old?q").withPath("a%2Fb").value // "//example.com/a%2Fb?q"
     * ```
     *
     * @throws IllegalArgumentException if the path is malformed, changes component roles or violates the
     *     path policy.
     */
    public fun withPath(path: String): HttpUri = construct(raw.copy(path = path), policies)

    /**
     * Uses [path] directly as the raw path and applies this URI's policies.
     * A valid standalone path must still fit the surrounding reference.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?open")
     * uri.withPath(uri.uriPath.appendSegment("a/b")).value // "/orders/a%2Fb?open"
     * ```
     *
     * @throws IllegalArgumentException if the path would change component roles or violate the path
     *     policy.
     */
    public fun withPath(path: UriPath): HttpUri = withPath(path.value)

    /**
     * Replaces the raw query without adding any escaping. Supply the text after `?`.
     * An empty string keeps the delimiter and `null` removes it.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?old#top")
     * uri.withQuery("").value // "/orders?#top"
     * uri.withQuery(null).value // "/orders#top"
     * ```
     *
     * @throws IllegalArgumentException if the raw query is malformed or introduces a fragment.
     */
    public fun withQuery(query: String?): HttpUri = construct(raw.copy(query = query), policies)

    /**
     * Replaces the entire query with the raw spelling of [query], including duplicate keys.
     *
     * ```kotlin
     * val query = UriQuery.parse("tag=a").appendData("tag", "b+c")
     * HttpUri.parse("/books").withQuery(query).value // "/books?tag=a&tag=b%2Bc"
     * ```
     */
    public fun withQuery(query: UriQuery): HttpUri = withQuery(query.value)

    /**
     * Sets the raw fragment without `#`. An empty string retains the delimiter and `null` removes it.
     *
     * ```kotlin
     * HttpUri.parse("/orders?draft#old").withFragment("").value // "/orders?draft#"
     * ```
     *
     * @throws IllegalArgumentException if the raw fragment contains an invalid character or escape.
     */
    public fun withFragment(fragment: String?): HttpUri = construct(raw.copy(fragment = fragment), policies)

    /**
     * Replaces one raw field. Use `null` to remove an optional field and `""` to clear the path.
     * The port accepts raw digits, including leading zeroes.
     *
     * ```kotlin
     * HttpUri.parse("/orders?old").replace(HttpUriComponent.Query, null).value // "/orders"
     * ```
     *
     * @throws IllegalArgumentException if the path is null or the replacement violates URI syntax,
     *     component roles or policies.
     */
    public fun replace(component: HttpUriComponent, value: String?): HttpUri =
        construct(raw.replace(component, value), policies)

    /**
     * Calls [transformer] once with the current raw field, including `null` for absence.
     * Applies [replace] to its result. Exceptions from the callback propagate to the caller.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders#top")
     * uri.transform(HttpUriComponent.Fragment) { it?.uppercase() }.value // "/orders#TOP"
     * ```
     *
     * @throws IllegalArgumentException if [replace] rejects the result.
     */
    public fun transform(component: HttpUriComponent, transformer: (String?) -> String?): HttpUri =
        replace(component, transformer(this.component(component)))

    /**
     * Copies the selected donor fields in one operation, including absence and the empty path.
     * With no selection the receiver keeps every field. See [overlayOnly] to skip absent fields.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?old#top")
     * uri.replaceFrom(HttpUri.parse("/new"), HttpUriComponent.Query).value // "/orders#top"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields cannot form a URI under the receiver's
     *     policies.
     */
    public fun replaceFrom(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        replaceFrom(donor, components.toSet())

    /**
     * Replaces [components] together before checking the resulting URI.
     * The receiver keeps its policies even when the donor supplies all seven fields.
     *
     * ```kotlin
     * val uri = HttpUri.parse("https://example.com/orders")
     * val remove = setOf(HttpUriComponent.Scheme, HttpUriComponent.Host)
     * uri.replaceFrom(HttpUri.parse(""), remove).value // "/orders"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields change roles or violate the receiver's
     *     policies.
     */
    public fun replaceFrom(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        transfer(donor, components, presentOnly = false)

    /**
     * Copies all donor fields except those listed, including absence. The receiver's policies
     * apply to the result. With no exclusions the donor supplies all fields.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?draft#top")
     * uri.replaceFromExcept(HttpUri.parse("/books"), HttpUriComponent.Query).value // "/books?draft"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields cannot form a URI under the receiver's
     *     policies.
     */
    public fun replaceFromExcept(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        replaceFromExcept(donor, components.toSet())

    /**
     * Skips donor fields in [components] and copies the rest together, including absent fields.
     * The receiver's path policy can still root a relative path when a host is added.
     *
     * ```kotlin
     * val keep = setOf(HttpUriComponent.Path, HttpUriComponent.Fragment)
     * val uri = HttpUri.parse("/orders?old#top")
     * uri.replaceFromExcept(HttpUri.parse("?new"), keep).value // "/orders?new#top"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields change roles or violate the receiver's
     *     policies.
     */
    public fun replaceFromExcept(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        replaceFrom(donor, HttpUriComponent.entries.toSet() - components)

    /**
     * Copies present donor components under the receiver's policies.
     * An empty path is skipped. Empty optional fields such as `?` count as present.
     * A new host can retain the receiver's user information and port. Check destination
     * permissions before forwarding credentials.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?old#top")
     * uri.overlay(HttpUri.parse("?")).value // "/orders?#top"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields cannot form a URI under the receiver's
     *     policies.
     */
    public fun overlay(donor: HttpUri): HttpUri = overlayOnly(donor, HttpUriComponent.entries.toSet())

    /**
     * Overlays only the listed fields that are present in [donor]. An empty selection changes nothing.
     * Use [replaceFrom] when absence should clear a field.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?old")
     * uri.overlayOnly(HttpUri.parse("/new"), HttpUriComponent.Query).value // "/orders?old"
     * ```
     *
     * @throws IllegalArgumentException if the selected fields cannot be combined under the receiver's
     *     policies.
     */
    public fun overlayOnly(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        overlayOnly(donor, components.toSet())

    /**
     * Overlays present fields in [components] together. An empty donor path leaves the path intact.
     *
     * ```kotlin
     * val fields = setOf(HttpUriComponent.Path, HttpUriComponent.Query)
     * HttpUri.parse("/orders?old").overlayOnly(HttpUri.parse("?new"), fields).value // "/orders?new"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields change roles or violate the receiver's
     *     policies.
     */
    public fun overlayOnly(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        transfer(donor, components, presentOnly = true)

    /**
     * Overlays present donor fields except those listed. With no exclusions this is [overlay].
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?old#top")
     * uri.overlayExcept(HttpUri.parse("?new#next"), HttpUriComponent.Query).value // "/orders?old#next"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields cannot form a URI under the receiver's
     *     policies.
     */
    public fun overlayExcept(donor: HttpUri, vararg components: HttpUriComponent): HttpUri =
        overlayExcept(donor, components.toSet())

    /**
     * Skips excluded and absent donor fields. The receiver's policies apply to the combined fields.
     * When changing the host, check any retained user information and port.
     *
     * ```kotlin
     * val keep = setOf(HttpUriComponent.Path, HttpUriComponent.Query)
     * HttpUri.parse("/orders?old").overlayExcept(HttpUri.parse("/new#top"), keep).value // "/orders?old#top"
     * ```
     *
     * @throws IllegalArgumentException if the combined fields change roles or violate the receiver's
     *     policies.
     */
    public fun overlayExcept(donor: HttpUri, components: Set<HttpUriComponent>): HttpUri =
        overlayOnly(donor, HttpUriComponent.entries.toSet() - components)

    /**
     * Collects donor fields before validating the combined candidate so related fields can change
     * together. With [presentOnly], skip absent fields and the empty path. Empty optional fields
     * still overwrite the receiver. The receiver supplies the policies for the final construction.
     */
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

    /**
     * Builds a URI from exactly the fields in [composition], keeping the current policies.
     * Unlike [componentsOnly], the result must be a valid URI with each selected field in its original role.
     * For example, projecting the path `//a` alone would turn it into an authority.
     *
     * ```kotlin
     * val uri = HttpUri.parse("https://example.com/books?lang=ja#top")
     * uri.compose(HttpUriComposition.Path_Query).value // "/books?lang=ja"
     * ```
     *
     * @throws IllegalArgumentException if the projection would change roles or require a policy
     *     conversion.
     */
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
     * Renders a string with the requested slash changes, leaving this URI untouched.
     * Applicability depends on the original structure. The text may parse as a different reference.
     * Like [toString], it includes any user information, query and fragment.
     *
     * ```kotlin
     * val uri = HttpUri.parse("//example.com/orders///?")
     * uri.value(without = setOf(UriSlash.AuthorityPrefix, UriSlash.Trailing)) // "example.com/orders?"
     * ```
     *
     * @throws IllegalArgumentException if [with] and [without] contain the same slash option.
     */
    public fun value(
        with:    Set<UriSlash> = emptySet(),
        without: Set<UriSlash> = emptySet(),
    ): String = RawUriOperations.represent(raw, with, without)

    /**
     * Lowercases the scheme and host, removes empty and default ports and trims port padding.
     * Decodes unreserved octets and uppercases the remaining escapes before removing dot segments
     * from rooted paths. An empty path becomes `/` for an absolute URI. Retains [policies].
     *
     * ```kotlin
     * val uri = HttpUri.parse("HTTPS://Example.COM:00443/a/../%7euser/%2f")
     * uri.normalize().value // "https://example.com/~user/%2F"
     * ```
     *
     * @throws IllegalArgumentException if normalization changes a component's role, for example by
     *     leaving a hostless path starting with `//`.
     */
    public fun normalize(): HttpUri = finish(RawUriOperations.normalize(raw), policies)

    /**
     * Resolves [reference] against this absolute base using RFC 3986 section 5.2.
     * Merges raw fields and removes literal dot segments as required, then applies this base's policies.
     * An empty reference inherits the path and query and clears the fragment.
     *
     * ```kotlin
     * val base = HttpUri.parse("https://example.com/a/b?old#top")
     * base.resolve(HttpUri.parse("../c")).value // "https://example.com/c"
     * ```
     *
     * @throws IllegalArgumentException if this URI is not absolute or the resolved fields cannot form a
     *     valid URI.
     */
    public fun resolve(reference: HttpUri): HttpUri =
        finish(RawUriOperations.resolve(raw, reference.raw), policies)

    /**
     * Resolves this reference against the absolute [base].
     * The result keeps this reference's policies. Use [resolve] on the base to keep its policies.
     *
     * ```kotlin
     * val base = HttpUri.parse("https://example.com/a/b?old")
     * HttpUri.parse("?").resolveAgainst(base).value // "https://example.com/a/b?"
     * ```
     *
     * @throws IllegalArgumentException if [base] is not absolute or the resolved fields cannot form a
     *     valid URI.
     */
    public fun resolveAgainst(base: HttpUri): HttpUri =
        finish(RawUriOperations.resolve(base.raw, raw), policies)

    /**
     * Compares just the selected raw fields, ignoring policies. An empty selection always matches.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders?draft")
     * uri.equalsOnly(HttpUri.parse("/orders"), HttpUriComponent.Path) // true
     * ```
     */
    public fun equalsOnly(other: HttpUri, vararg components: HttpUriComponent): Boolean =
        equalsOnly(other, components.toSet())

    /**
     * Compares the raw values in [components]. A missing field differs from an empty one.
     *
     * ```kotlin
     * val fields = setOf(HttpUriComponent.Path, HttpUriComponent.Query)
     * HttpUri.parse("/a?").equalsOnly(HttpUri.parse("/a"), fields) // false
     * ```
     */
    public fun equalsOnly(other: HttpUri, components: Set<HttpUriComponent>): Boolean =
        components.all { component(it) == other.component(it) }

    /**
     * Compares every raw field except the listed ones. With no exclusions this is [equals].
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders#top")
     * uri.equalsExcept(HttpUri.parse("/orders#items"), HttpUriComponent.Fragment) // true
     * ```
     */
    public fun equalsExcept(other: HttpUri, vararg components: HttpUriComponent): Boolean =
        equalsExcept(other, components.toSet())

    /**
     * Compares raw fields outside [components]. Ports are compared by their original spelling.
     *
     * ```kotlin
     * val skip = setOf(HttpUriComponent.Scheme, HttpUriComponent.Host)
     * HttpUri.parse("//a:080").equalsExcept(HttpUri.parse("//b:80"), skip) // false
     * ```
     */
    public fun equalsExcept(other: HttpUri, components: Set<HttpUriComponent>): Boolean =
        equalsOnly(other, HttpUriComponent.entries.toSet() - components)

    /**
     * Compares all raw fields using [comparison] for the path only.
     * Ignoring trailing slashes still distinguishes an empty path from the root.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/orders///?open")
     * uri.equalsWith(HttpUri.parse("/orders?open"), TrailingSlashComparison.Ignore) // true
     * ```
     */
    public fun equalsWith(other: HttpUri, comparison: TrailingSlashComparison): Boolean =
        equalsOnlyWith(other, comparison, HttpUriComponent.entries.toSet())

    /**
     * Compares only the listed fields. Applies [comparison] only when the path is selected.
     *
     * ```kotlin
     * val uri = HttpUri.parse("/a/?draft")
     * val other = HttpUri.parse("/a?final")
     * uri.equalsOnlyWith(other, TrailingSlashComparison.Ignore, HttpUriComponent.Path) // true
     * ```
     */
    public fun equalsOnlyWith(
        other: HttpUri,
        comparison: TrailingSlashComparison,
        vararg components: HttpUriComponent,
    ): Boolean = equalsOnlyWith(other, comparison, components.toSet())

    /**
     * Compares [components] under the requested trailing slash rule.
     * Interior slashes remain significant even when trailing ones are ignored.
     *
     * ```kotlin
     * val paths = setOf(HttpUriComponent.Path)
     * val uri = HttpUri.parse("/a//b/")
     * uri.equalsOnlyWith(HttpUri.parse("/a/b"), TrailingSlashComparison.Ignore, paths) // false
     * ```
     */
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

    /**
     * Compares all fields except the listed ones. Only a retained path uses [comparison].
     *
     * ```kotlin
     * val uri = HttpUri.parse("/a/?draft")
     * val other = HttpUri.parse("/a?final")
     * uri.equalsExceptWith(other, TrailingSlashComparison.Ignore, HttpUriComponent.Query) // true
     * ```
     */
    public fun equalsExceptWith(
        other: HttpUri,
        comparison: TrailingSlashComparison,
        vararg components: HttpUriComponent,
    ): Boolean = equalsExceptWith(other, comparison, components.toSet())

    /**
     * Omits [components] before comparing. With the path excluded, [comparison] has no effect.
     *
     * ```kotlin
     * val skip = setOf(HttpUriComponent.Path, HttpUriComponent.Fragment)
     * val uri = HttpUri.parse("/a?draft")
     * uri.equalsExceptWith(HttpUri.parse("/b?draft#top"), TrailingSlashComparison.Exact, skip) // true
     * ```
     */
    public fun equalsExceptWith(
        other: HttpUri,
        comparison: TrailingSlashComparison,
        components: Set<HttpUriComponent>,
    ): Boolean = equalsOnlyWith(other, comparison, HttpUriComponent.entries.toSet() - components)

    /**
     * Compares the raw components and all retained policies.
     * Equal spellings can still behave differently when a later operation changes the URI.
     *
     * ```kotlin
     * val a = HttpUri.parse("/orders")
     * val b = a.withPolicies(a.policies.copy(repeatedPathSlashes = RepeatedPathSlashes.Collapse))
     * a == b // true
     * a.equalsIncludingPolicies(b) // false
     * ```
     */
    public fun equalsIncludingPolicies(other: HttpUri): Boolean = this == other && policies == other.policies

    /**
     * Compares all seven raw components exactly, ignoring retained policies.
     * Case, percent spelling and empty delimiters are significant.
     *
     * ```kotlin
     * HttpUri.parse("/%2f") == HttpUri.parse("/%2F") // false
     * ```
     */
    override fun equals(other: Any?): Boolean = other is HttpUri && raw == other.raw

    /**
     * Hashes the seven raw fields used by [equals]. Policies do not contribute to the hash.
     *
     * ```kotlin
     * val a = HttpUri.parse("/orders")
     * val b = HttpUri.fromComponents(path = "/orders")
     * a.hashCode() == b.hashCode() // true
     * ```
     */
    override fun hashCode(): Int = raw.hashCode()

    /**
     * Returns the complete raw URI. User information, query and fragment are visible.
     * Redact sensitive fields before logging.
     *
     * ```kotlin
     * HttpUri.parse("//example.com:00443/a?#").toString() // "//example.com:00443/a?#"
     * ```
     */
    override fun toString(): String = value

    public companion object {

        /**
         * Parses an ASCII HTTP(S) URI or scheme-less reference, then applies [policies].
         * Preserves raw escapes and empty delimiters. No network access or implicit escaping occurs.
         *
         * ```kotlin
         * val uri = HttpUri.parse("HTTPS://Example.COM:00443/orders?#")
         * uri.rawPort // "00443"
         * uri.query // ""
         * uri.fragment // ""
         * ```
         *
         * @throws IllegalArgumentException if [raw] is malformed, uses an unsupported scheme or contains
         *     a port outside the nonnegative Int range.
         */
        public fun parse(raw: String, policies: HttpUriPolicies = HttpUriPolicies()): HttpUri =
            finish(HttpUriParser.parse(raw), policies)

        /**
         * Assembles raw component text without its delimiters. Use `null` for absent optional fields.
         * A host and a nonempty relative path trigger the path policy. By default the path gains
         * a leading slash and keeps its dot segments. The combined fields must retain their roles.
         *
         * ```kotlin
         * val uri = HttpUri.fromComponents(host = "example.com", path = "a/../b", query = "")
         * uri.value // "//example.com/a/../b?"
         * ```
         *
         * @throws IllegalArgumentException if the components are invalid, the numeric port overflows or a
         *     policy rejects the combination.
         */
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

        /**
         * Creates a mutable builder with empty components and the supplied [policies].
         * [HttpUriBuilder.build] validates the complete set of fields and applies the policies.
         *
         * ```kotlin
         * val builder = HttpUri.builder().scheme("https").path("orders")
         * builder.host("example.com").build().value // "https://example.com/orders"
         * ```
         */
        public fun builder(policies: HttpUriPolicies = HttpUriPolicies()): HttpUriBuilder =
            HttpUriBuilder(RawComponents(), policies)

        /**
         * Assembles a URI with a standalone [path] and an optional raw query.
         * Keeps the path's escapes and checks that the path fits the enclosing reference.
         *
         * ```kotlin
         * val path = UriPath.parse("/books").appendSegment("a/b")
         * HttpUri.fromComponents(path = path, query = "preview").value // "/books/a%2Fb?preview"
         * ```
         *
         * @throws IllegalArgumentException if the combined fields are invalid or a policy rejects the
         *     path.
         */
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

        /**
         * Assembles a URI with a raw path and a present [query]. An empty query contributes `?`.
         *
         * ```kotlin
         * val query = UriQuery.parse("")
         * HttpUri.fromComponents(path = "/books", query = query).value // "/books?"
         * ```
         *
         * @throws IllegalArgumentException if the combined fields are invalid or a policy rejects the
         *     path.
         */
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

        /**
         * Uses both component values directly. Applies [policies] to the assembled URI,
         * preserving the order and spelling of the query fields.
         *
         * ```kotlin
         * val path = UriPath.fromSegments(listOf("catalog", "books"))
         * val query = UriQuery.parse("tag=a&tag=b")
         * val uri = HttpUri.fromComponents(host = "example.com", path = path, query = query)
         * uri.value // "//example.com/catalog/books?tag=a&tag=b"
         * ```
         *
         * @throws IllegalArgumentException if the combined fields are invalid or a policy rejects the
         *     path.
         */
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

        /**
         * Assembles fields from factories, builder edits and replacements. Only a nonempty relative
         * path paired with a host needs a provisional leading slash for the structural check.
         * Validate that candidate before the path policy can remove dot segments. Otherwise a path
         * such as `x%/../a` could lose its malformed escape before validation.
         * Parsing and exact projection have their own entry points and never apply this rooting rule.
         *
         * @throws IllegalArgumentException if a field is invalid, the port overflows or a policy
         *     rejects the path.
         */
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

        /**
         * Checks the intended roles before applying maintained policies and checks again if they
         * change the fields. The constructor then enforces the numeric port bound.
         */
        private fun finish(raw: RawComponents, policies: HttpUriPolicies): HttpUri {
            raw.checked()
            val maintained = maintain(raw, policies)
            if (maintained != raw) maintained.checked()
            return HttpUri(maintained, policies)
        }

        /**
         * Applies only the persistent case and repeated-slash rules. The relative-path policy
         * belongs to [construct]. Exact composition also uses this result to detect a required change.
         */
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

/** Reads raw spelling for selection and comparison, including empty or zero-padded ports. */
private fun RawComponents.component(component: HttpUriComponent): String? = when (component) {
    HttpUriComponent.Scheme   -> scheme
    HttpUriComponent.UserInfo -> userInfo
    HttpUriComponent.Host     -> host
    HttpUriComponent.Port     -> port
    HttpUriComponent.Path     -> path
    HttpUriComponent.Query    -> query
    HttpUriComponent.Fragment -> fragment
}

/**
 * Stages one field without validating the whole candidate. Only the path requires a string.
 * This allows several fields to change together before the caller checks their roles.
 */
private fun RawComponents.replace(component: HttpUriComponent, value: String?): RawComponents = when (component) {
    HttpUriComponent.Scheme   -> copy(scheme = value)
    HttpUriComponent.UserInfo -> copy(userInfo = value)
    HttpUriComponent.Host     -> copy(host = value)
    HttpUriComponent.Port     -> copy(port = value)
    HttpUriComponent.Path     -> copy(path = requireNotNull(value) { "URI path requires a string." })
    HttpUriComponent.Query    -> copy(query = value)
    HttpUriComponent.Fragment -> copy(fragment = value)
}
