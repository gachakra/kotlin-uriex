# ADR 0006 — Distinguish raw, explicit numeric and effective port

- Status: Accepted
- Date: 2026-12-21

## Decision

Expose optional raw port spelling as String?, and explicit numeric and effective ports as Int?. Distinguish absent (null), present empty (""), zero and zero-padded digits. An explicit numeric port must fit a nonnegative signed Int in a completed HTTP URI. Leading zeroes do not count towards a fixed digit-length limit. An out-of-range value is rejected at completed-value construction, not conflated with an absent value.

The RFC 3986 grammar parser still identifies port syntax as zero or more ASCII decimal digits. The narrower integer-domain invariant is explicit in HttpUri and does not imply a network-port range check. An effective port uses the explicit numeric value if present, otherwise the default of an explicitly present HTTP or HTTPS scheme; a scheme-less reference has no inferred default.

withPort(Int?) and the builder's port(Int?) use canonical decimal spelling; withRawPort(String?) and rawPort(String?) retain spelling. Normalization continues to operate on the spelling of already-valid values and explicitly removes empty and default ports. The raw tuple remains the authoritative value.

## Alternatives

BigInteger would preserve effectively arbitrary numeric ports but make ordinary JVM network/API integration less natural. Long extends the numeric range beyond practical port numbers without eliminating the theoretical RFC syntax limit. Int is deliberately selected for interoperability and usability; the transport's 16-bit port range is a separate responsibility.

## Consequences

This narrows the completed-value contract from the grammar-level range discussed in ADR 0003. It does not imply that every syntactically valid raw reference can become a supported HttpUri, or that every supported HttpUri is a usable network endpoint.
