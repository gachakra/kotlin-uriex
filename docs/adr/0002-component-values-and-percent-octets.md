# ADR 0002 — Component values and percent octets

- Status: Proposed (implementation for review)
- Date: 2026-12-21

## Decision

Represent standalone raw path and query values as final immutable classes with private constructors and checked factories. A standalone component is not a completed URI; path `a:b` and `//a` are legitimate standalone paths even where enclosing URI syntax would change their roles.

Validate ASCII RFC 3986 component grammar (pchar, path slash, query slash and question mark); reject malformed escapes and raw Unicode. Accept percent-encoded arbitrary octets without assuming UTF-8. Encode unencoded text strictly as UTF-8, escaping all bytes except ASCII unreserved characters. Never apply form-encoding semantics or decode a literal plus as space.

`UriBytes` is a small octet value with content equality, defensive copies and explicit strict UTF-8 interpretation. Decoded byte views are lossless. Text views throw when a decoded field is not valid UTF-8. Decoded query key selection compares octets against UTF-8-encoded key data, without forcing unrelated fields into text. Raw equality remains exact.

Path operations retain slash and empty segment spelling, join by sharing one junction slash, and encode each unencoded segment as one nonempty segment. Dot removal requires rooted form (empty is unchanged). The lexical hierarchy distinguishes trailing empty segments and does not imply routing or filesystem equivalence.

Query field interpretation splits on literal ampersand and the first literal equals sign. Preserve duplicates, order, empty keys/fields, absent values and explicit empty values. A singleton empty valueless field has no exact representation and is rejected at construction/selection. Empty query means zero fields. Field DTOs are inspected or assembled; factories validate them. Byte append and text append are explicit and preserve all prior raw spelling.

## Alternatives

JDK decoded URI properties may replace malformed UTF-8 and the multi-component constructor quotes existing percent escapes. Neither provides a suitable lossless component codec. Mutable byte arrays as value state would violate immutability and content equality. Inline value classes remain a possible future optimization, not a prerequisite.

## Consequences

No external runtime dependency. The public types are provisional pending review. IRI handling, form encoding, map conversion and implicit normalization are outside this contract.
