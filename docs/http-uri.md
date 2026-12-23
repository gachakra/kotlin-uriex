# HTTP URI values

A completed HTTP URI preserves its current raw spelling and component roles. Relative references are supported; absolute references require an HTTP(S) scheme and a nonempty host.

~~~kotlin
val uri = HttpUri.parse("HTTPS://Reader@Example.COM:00443/Orders?flag#")
val origin = uri.compose(HttpUriComposition.Origin)
// HTTPS://Example.COM:00443

val result = uri
    .withPath(uri.uriPath.appendSegment("a/b"))
    .withQuery(uri.uriQuery!!.appendData("name", "a+b"))
// HTTPS://Reader@Example.COM:00443/Orders/a%2Fb?flag&name=a%2Bb#
~~~

## Constructing with component values

~~~kotlin
val path = UriPath.fromSegments(listOf("catalog", "books"))
val query = UriQuery.fromPairs(listOf(QueryField("includeArchived", null)))
val uri = HttpUri.fromComponents(
    scheme = "https",
    host = "example.com",
    path = path,
    query = query,
)
// https://example.com/catalog/books?includeArchived

val next = uri.toBuilder().host("preview.example.com").rawPort("08443").build()
~~~

An empty optional field (such as query in "/?") is not absent. An empty path is always a string. Selection retains absent values under selected keys; composition retains only the requested roles and validates the resulting URI.

## Policies

~~~kotlin
val policies = HttpUriPolicies(
    whenRelativePathWithHost = WhenRelativePathWithHost.ToAbsoluteRemovingDots,
    schemeAndHostCase = SchemeAndHostCase.LowerCase,
    repeatedPathSlashes = RepeatedPathSlashes.Collapse,
)
val uri = HttpUri.fromComponents(
    scheme = "HTTPS", host = "Example.COM", path = "a//../b", policies = policies,
)
// https://example.com/a/b
~~~

Change selected policies with `uri.policies.copy(...)` and `uri.withPolicies(...)`. Preserve does not restore erased spelling. A policy choice does not establish transport safety. Raw equality and hashCode compare only the current fields; `equalsIncludingPolicies` compares fields and retained settings.

`replaceFrom` transfers selected fields including absence; `overlay` transfers only present fields. Both apply the receiver's settings after checking the combined candidate. The mutable builder permits temporarily incomplete candidates but never produces an unchecked value.

## Explicit operations

~~~kotlin
val base = HttpUri.parse("HTTPS://Example.COM:00443/a/b?old")
val resolved = base.resolve(HttpUri.parse("?new"))
// HTTPS://Example.COM:00443/a/b?new

val normalized = resolved.normalize()
// https://example.com/a/b?new

val display = HttpUri.parse("//example.com/orders///?")
    .value(without = setOf(UriSlash.AuthorityPrefix, UriSlash.Trailing))
// example.com/orders?
~~~

Resolution selects and merges raw components according to RFC 3986, then applies the receiver's policies. Normalization explicitly changes spelling. Representation returns text only and may not be an equivalent URI. None changes the receiver.

## Ports

~~~kotlin
val uri = HttpUri.parse("https://example.com:00443")
uri.rawPort       // "00443"
uri.port          // 443
uri.effectivePort // 443
uri.withPort(8443)
uri.withRawPort("08443")
~~~

Numeric ports use nonnegative Int values, not the 16-bit transport range. An absent or empty field has no explicit numeric value. Only an explicit HTTP(S) scheme supplies an effective default. Out-of-range numeric input is rejected; raw zero padding is retained where the integer value fits.
