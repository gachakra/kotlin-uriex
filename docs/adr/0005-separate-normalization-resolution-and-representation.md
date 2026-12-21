# ADR 0005 — Separate normalization, resolution and representation

- Status: Proposed (implementation for review)
- Date: 2026-12-21

## Decision

Normalization is explicit. Lowercase scheme and raw host while retaining IP literal spelling apart from case; decode only ASCII unreserved octets and uppercase remaining percent escapes. Normalize port digits without a numeric overflow boundary, drop empty ports and explicit HTTP(S) default ports, and root an empty path only with an explicit scheme. Remove literal dots from rooted paths after percent normalization, but preserve rootless dot segments. Validate resulting roles before and after maintained policies.

Resolution implements the RFC 3986 section 5.2 selection rules directly on checked HTTP URI tuples. An absolute base is required. An explicit scheme or authority replaces the authority as a group. A reference with no scheme, authority or path inherits the base path and, if absent in the reference, its query. The fragment is always taken from the reference. Rooted path merging and literal dot removal precede retained receiver policies. No decoding or implicit normalization occurs.

Transient representation applies the three slash options only where allowed by the original tuple: scheme-bearing authority retains its prefix, host-bearing paths retain the host/path boundary, hostless empty and root paths are unchanged. Results are strings, not newly validated URI values. A conflicting request for the same slash option is rejected. Trailing-slash comparison is a separate transient condition and never equates an empty path with a nonempty slash-only path.

## Alternatives

JDK native resolution and normalization fail some required cases identified in ADR 0003. Treating representation as a mutation would conflate formatting and structure. Treating normalized equality or transient trailing-slash comparison as ordinary equals/hashCode would undermine exact raw comparison.

## Consequences

The current value and policies are immutable. Normalization and resolution do not commute in general, and no operation establishes network identity or security equivalence. The HTTP scope deliberately excludes non-HTTP absolute references from otherwise general RFC resolution fixtures.
