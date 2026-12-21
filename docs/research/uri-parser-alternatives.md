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

## Conclusion

Retain a small checked internal parser rather than layering compensating parsers over a runtime dependency. The decision is about the selected scope, not a general ranking of libraries. Re-evaluate if future versions or requirements change.

References: [RFC 3986](https://www.rfc-editor.org/rfc/rfc3986), [JDK 25 URI](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/URI.html), [Jena IRI3986](https://github.com/apache/jena/tree/main/jena-iri3986), [kuri](https://github.com/dexpace/kuri).
