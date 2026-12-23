# JVM URI parser alternatives

The [JDK probe](native-uri-probe.md) motivated evaluation of other parsers. The objective is lossless RFC 3986 component structure, not URL canonicalization or network client behavior.

## Direct observations

Synthetic references were parsed on Eclipse Temurin 25.0.5.1. The following are observations of the named versions, not exhaustive conformance results.

| Input or operation | Jena IRI3986 6.4.0 | kuri 0.1.0 |
| --- | --- | --- |
| `HTTPS://Reader@Example.COM:00443/Orders?flag#` | All raw components retained | Port rendered as 443 |
| `https://example.com:/` | Empty raw port retained | Empty port lost |
| `https://example.com:2147483648/` | NumberFormatException | Rejected |
| `https://exa%6Dple.com/`, `https://_service.example/` | Host retained | Host retained |
| `https://[v1.a]/` | Accepted | Accepted |
| `https://[Vf.a:b]/` | Rejected | Accepted |
| `https://[v1.]/` | Incorrectly accepted | Rejected |
| `https://example.com/é` | Accepted as IRI | Accepted |
| `https://example.com/ ` | Rejected | Accepted |
| `https://user@@example.com/` | Rejected | Accepted |
| Empty/query-only/fragment-only reference | Preserved | Preserved |
| Query-only and empty reference resolution | Retains base path | Retains base path |

Jena's standalone `org.apache.jena:jena-iri3986` has no external runtime dependencies and provides string port/accessor APIs. However, its HTTP-specific checks use numeric conversion; default URI grammar handling includes IRI input. kuri's immutable multiplatform URI model offers typed host categories and explicit normalization. Its integer port and permissive parser do not implement the required raw contract as-is.

## Additional library survey

These entries are based on published source or API inspection, not comprehensive execution tests.

| Library | Finding |
| --- | --- |
| [Urin 5.13](https://urin.sourceforge.net/) | RFC 3986-oriented Java parser and generator. The Port source accepts digit strings but passes nonempty strings through BigInteger.toString(), so leading-zero raw spelling is lost. |
| [Spring Web 7.0.8](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/util/UriComponentsBuilder.html) | Exposes RFC and WHATWG parsing profiles; the RFC result is fed into a query-parameter builder. Source inspection shows empty query is not retained by its query method and fields are interpreted by a matcher and grouped by name, rather than kept as a single raw field. |
| [Apache HttpComponents Core 5.4.2](https://hc.apache.org/httpcomponents-core-5.4.x/current/httpcore5/apidocs/org/apache/hc/core5/net/URIBuilder.html) | URIBuilder(String) delegates to new java.net.URI, retaining the native type's input limitations. It is a builder, not an independent grammar foundation. |
| [Eclipse RDF4J ParsedIRI](https://rdf4j.org/javadoc/5.0.3/org/eclipse/rdf4j/common/net/ParsedIRI.html) | Exposes raw components but numeric Int port, not a raw port accessor. Requires additional preservation logic. |
| [Ktor Url](https://api.ktor.io/ktor-http/io.ktor.http/-url/index.html) | HTTP-client URL model with Int specifiedPort and interpreted Parameters. Useful as an integration target, not a raw reference model. |
| [uriparser](https://uriparser.github.io/) | RFC 3986 parser in C; a native binding would add platform/distribution responsibility to a JVM-first package. Potential independent oracle for future differential testing, not a chosen runtime dependency. |

## Automated independent comparison

The owner confirmed the internal parser and a test-only comparison dependency on 2026-12-21. The standalone `org.apache.jena:jena-iri3986:6.4.0` module supplies its own parser, not the Jena core JDK provider. Bytecode dependency inspection (`jdeps -verbose:class`) of this version found no reference to `java.net.URI`.

`JenaComparisonTest` uses `IRI3986.createSyntax` and raw field accessors; scheme-specific warnings do not define the lexical comparison. This differs from comparing fully validated, scheme-specific IRI values. The tests include:

- 9,720 generated authority references combining scheme, user information, host, port, path, query and fragment spellings and presence.
- 72 generated relative references and 42 IPv6 address cases, including compressed forms and embedded IPv4.
- Shared malformed inputs, explicit profile differences, known implementation differences and selected reference resolution examples with independently specified expected results.

Further observations from `createSyntax` on this pinned version:

| Input | RFC 3986 / UriEx contract | Jena 6.4.0 |
| --- | --- | --- |
| `//[::0DB8:A:0:0123:f:0:1]/` | Valid: one compressed hextet | Rejected |
| `//[1:2:3:4:5::192.0.2.1]/` | Valid: one compressed hextet before IPv4 | Rejected |
| `//[1::2::3]` | Invalid: repeated compression | Accepted |
| `//[::1]suffix` | Invalid: suffix outside the IPv6 brackets | Accepted |
| `//[::ffff:192.00.2.1]` | Invalid: leading zero in IPv4 decimal octet | Accepted |

The tests do not skip arbitrary disagreements. A changed observation after a dependency update requires review against the RFC; a Jena fix is not an instruction to change UriEx behavior. The Jena dependency is scoped to `testImplementation` only. No RDF framework or Jena classes are required at runtime.

## Conclusion

Retain a small checked internal parser rather than layering compensating parsers over a runtime dependency. The decision is about the selected scope, not a general ranking of libraries. Re-evaluate if future versions or requirements change.

References: [RFC 3986](https://www.rfc-editor.org/rfc/rfc3986), [JDK 25 URI](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/URI.html), [Jena IRI3986](https://github.com/apache/jena/tree/main/jena-iri3986), [kuri](https://github.com/dexpace/kuri).
