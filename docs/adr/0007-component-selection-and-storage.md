# ADR 0007 — Component selection and storage

- Status: Proposed
- Date: 2026-12-24

## Context

[ADR 0004](0004-http-uri-construction-and-composition.md) describes two operations. A caller can inspect any set of raw fields, including absent ones. Building a URI with `compose` requires a named projection whose selected fields survive validation in their original roles. For example, selecting the path of `https://example.com//shop` returns `//shop`. Composing that path alone must fail because the parser would read `shop` as a host.

The [PHP implementation](https://github.com/gachakra/php-uriex/blob/ca0354cb172252f44151eef3976e5431715fdbf2/src/Composition/HttpUriComposition.php) combines explicit bit positions. This makes the relationship between projections visible. In Kotlin, [HttpUriComposition](../../src/main/kotlin/dev/notonza/uriex/composition/HttpUriComposition.kt) currently lists the individual components for each entry. Its private selection uses `selected.toSet()` and its public getter returns a snapshot. The code assigns no bit positions.

## Proposal

Keep the existing typed API. Accept individual `HttpUriComponent` values, varargs or a `Set<HttpUriComponent>` for selection. Keep the 16 named projections as the input to `compose`. The spelling of the enum entries is a [separate decision](0008-composition-entry-names.md).

Express shared membership explicitly where it makes the projection definitions easier to review. The following identities describe the current entries and can be checked independently of their storage.

```kotlin
val origin = HttpUriComposition.Origin.components
val withPath = origin + HttpUriComponent.Path
check(withPath == HttpUriComposition.Origin_Path.components)
check(withPath + HttpUriComponent.Query == HttpUriComposition.Origin_Path_Query.components)
```

`Origin` includes the scheme, host and raw port. `Authority` includes user information, host and raw port. Deriving one group from the wrong base could carry user information into an origin projection. Any shared definition must keep these two groups distinct.

## Storage alternatives

| Representation | Benefit | Cost |
| --- | --- | --- |
| Current Kotlin sets | Direct membership checks with no extra type or numeric mapping | `compose` currently obtains a snapshot even though it only needs membership checks |
| Private [EnumSet](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/EnumSet.html) | JVM bit-vector storage and iteration in enum declaration order | Mutable state must remain private. Returning a snapshot still involves copying |
| Explicit integer masks | Stable bit positions could support a specified interchange format | Requires a bit assignment, validation of unknown bits and a compatibility policy |

Keep the current storage while evaluating `EnumSet` and an internal membership check separately. Keep the backing set private even when the return type is read-only. If an interchange format becomes necessary, define its bit positions explicitly. An enum's `ordinal` changes when entries move.

## Consequences and open questions

No representation change is implemented here. A future implementation should preserve declaration order in selection results, empty selections, all 16 projections, raw port spelling and rejection of invalid projections. Check that a caller modifying a returned set from Java cannot change later compositions. Compare the cost of snapshot creation and membership checks before claiming a speed or allocation benefit.
