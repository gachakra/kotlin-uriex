# ADR 0004 — HTTP URI construction and composition

- Status: Proposed (implementation for review)
- Date: 2026-12-21

## Decision

Use a final immutable HttpUri with a private constructor and a validated raw tuple. Kotlin properties expose raw component spelling; optional presence is independent of emptiness. UriPath and UriQuery can be supplied directly to factories, builder and replacement operations. Use String? and a non-null component overload for query operations so a Kotlin null removes the query unambiguously. Numeric port accessor design is tracked separately.

Use three closed enum policy types and an immutable typed HttpUriPolicies data class instead of a generic policy registry. Partial policy changes use copy on existing settings. The builder stores unchecked candidate fields until build(), allowing atomic combinations. Conditional rooting of a nonempty rootless path for a nonempty host is the only repair before checking component roles. Validate before any dot removal and before maintained case/slash conversion, then revalidate the final tuple.

Selection uses individual enum cases, varargs or sets and snapshots in declaration order. Named compositions retain exactly their selected roles and reject non-representable projections rather than applying construction repairs. The 16 closed projections correspond to the HTTP URI composition vocabulary. Use compose() rather than the Kotlin reserved word as.

Replacement copies selected fields atomically, including absence. Overlay only copies present values; empty optional fields are present, but an empty path is skipped. Receiver policy settings apply. A transform invokes its callback once and performs checked replacement.

Raw structural equality and hashCode exclude policies; equalsIncludingPolicies explicitly compares the complete retained state. This implies equal values with different retained settings can behave differently in later construction; callers needing policy-sensitive keys should model that explicitly.

## Alternatives

A vararg of heterogeneous policies needs duplicate-type checks and a marker abstraction. Named parameters and typed copy already enforce one policy per type. A public data class for completed URI values would expose unchecked copy. A bitmask API is unnecessary for Kotlin's typed sets. The selected API deliberately does not assume PHP serialization compatibility.

## Consequences

The public surface is provisional pending batch review. No runtime dependency is added. Normalization, resolution, presentation controls and numeric port operations are separate work; no security equivalence or network validation is implied.
