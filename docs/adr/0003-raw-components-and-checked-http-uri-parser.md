# ADR 0003 — Raw components and checked HTTP URI parsing

- Status: Accepted
- Date: 2026-12-21

## Context

The JDK 25 URI probe and the [alternative parser survey](../research/uri-parser-alternatives.md) show that no evaluated library meets all of the intended lossless HTTP URI requirements directly. The JDK models legacy RFC 2396 syntax, loses server-authority roles for some valid RFC 3986 reg-names, and rejects IPvFuture. Alternatives improve individual aspects but have other validation, spelling or dependency tradeoffs.

## Decision

Keep the seven raw components as the sole lexical value of a completed HTTP URI. Only path is necessarily a string; absence of other fields is represented by null. In particular, empty and absent port, query, fragment and userinfo remain distinct. The internal tuple is an unchecked candidate, not a public constructor or a completed value.

The internal parser implements the ASCII URI-reference grammar in RFC 3986 for HTTP(S) absolute references and scheme-less references, with a nonempty host whenever authority is present. Validate percent triplets, component character sets, decimal port spelling, IPv6 (including embedded IPv4), and IPvFuture. Do not perform network access, DNS validation, IRI conversion or implicit escaping.

Rendering and reparsing a construction candidate must recover all seven intended fields, not just succeed syntactically. This prevents delimiters in a supplied component from migrating to another role. Conditional rooting, maintained policies, composition, normalization and resolution have their own construction contracts; none can silently repair an invalid input outside those contracts.

Use `java.net.URI` for explicit interoperability only where its representation is compatible. Neither its equality nor its decoding, normalization or resolution defines UriEx semantics.

### Independent parser comparison (2026-12-21)

Keep Apache Jena IRI3986 6.4.0 as a pinned test-only dependency. Use its independent parser to compare both spelling and all seven raw fields on shared inputs, and to cross-check selected reference resolutions. Do not delegate production parsing to Jena or treat agreement with it as proof of correctness. RFC 3986 and the HTTP UriEx model remain the sources of the contract. Version-specific differences are explicit regression cases, not a blanket exception for disagreements.

## Consequences

- No additional runtime dependency or duplicated persistent native object.
- The library owns correctness of the limited parser. Tests must cover both accepted and rejected references, boundary grammar, exact rendering and structural role preservation. The test suite is not an exhaustive RFC conformance certification.
- General URI schemes, IRI/IDNA handling, IPv6 zone identifiers and network destination suitability are deliberately outside this initial HTTP URI contract.
- Keep public HTTP URI construction checked; a public data class copy operation must not bypass validation.
