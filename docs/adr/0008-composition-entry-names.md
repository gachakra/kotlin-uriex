# ADR 0008 — Naming HTTP URI composition entries

- Status: Accepted
- Date: 2026-12-24

## Context

Ten of the sixteen [HttpUriComposition](../../src/main/kotlin/dev/notonza/uriex/composition/HttpUriComposition.kt) entries use underscores between mixed-case names, such as `Origin_Path_Query`. These names match the PHP API. [Kotlin conventions](https://kotlinlang.org/docs/coding-conventions.html#property-names) allow both upper camel case and uppercase names separated by underscores.

## Decision

Keep the existing names. In `HttpUriComposition`, an underscore separates components or component groups. `Path_Query` combines Path and Query. In `Origin_Path_Query`, Origin stands for the scheme, host and raw port. `WithoutQuery` stays together because it describes a single exclusion.

Suppress `EnumEntryName` on this enum alone. Keep the usual naming checks for other enums.

## Options considered

| Convention | Examples | Trade-off |
| --- | --- | --- |
| Upper camel case | `OriginPathQuery`, `HostPortPath`, `WithoutFragment` | Matches `HttpUriComponent.UserInfo` and `UriSlash.AuthorityPrefix`. Group boundaries rely on capital letters |
| Uppercase with underscores | `ORIGIN_PATH_QUERY`, `HOST_PORT_PATH`, `WITHOUT_FRAGMENT` | Keeps visible word boundaries and follows common Java usage. Consistency within this enum would also rename `Full` and `Origin` |
| Existing mixed style | `Origin_Path_Query`, `Host_Port_Path`, `WithoutFragment` | Keeps current references and PHP spelling. Requires a local exception to the naming convention |

## Consequences

Kotlin and Java callers keep their existing references. The strings exposed by `name` and accepted by `valueOf` stay the same. The naming decision is independent of [component storage](0007-component-selection-and-storage.md).
