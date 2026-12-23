# ADR 0008 — Naming HTTP URI composition entries

- Status: Proposed
- Date: 2026-12-24

## Context

Ten of the sixteen [HttpUriComposition](../../src/main/kotlin/dev/notonza/uriex/composition/HttpUriComposition.kt) entries use underscores between mixed-case names, such as `Origin_Path_Query`. The separators make the component groups easy to scan and follow the PHP names. IntelliJ flags this mixed style. [Kotlin conventions](https://kotlinlang.org/docs/coding-conventions.html#property-names) allow both upper camel case and uppercase names separated by underscores.

## Options

| Convention | Examples | Trade-off |
| --- | --- | --- |
| Upper camel case | `OriginPathQuery`, `HostPortPath`, `WithoutFragment` | Matches `HttpUriComponent.UserInfo` and `UriSlash.AuthorityPrefix`. Group boundaries rely on capital letters |
| Uppercase with underscores | `ORIGIN_PATH_QUERY`, `HOST_PORT_PATH`, `WITHOUT_FRAGMENT` | Keeps visible word boundaries and follows common Java usage. Consistency within this enum would also rename `Full` and `Origin` |
| Existing mixed style | `Origin_Path_Query`, `Host_Port_Path`, `WithoutFragment` | Keeps current references and PHP spelling. The IDE warning remains unless explicitly suppressed |

## Proposal

Prefer one Kotlin convention throughout this enum. Upper camel case would preserve the six existing entries that already follow that style. Uppercase with underscores remains an option if explicit separators matter more for reading long compositions. The choice is open. This record leaves the current names and inspections unchanged.

## Compatibility and follow-up

An entry name is visible to Kotlin and Java callers, compiled code, `name`, `valueOf` and any data stored by name. Before renaming, assess those callers and any migration needs. Update references, tests and KDoc examples together, including the `Path_Query` example in [HttpUri.compose](../../src/main/kotlin/dev/notonza/uriex/HttpUri.kt).

A rename should preserve the declaration order, component membership and projection results. It can be reviewed independently of [the storage proposal](0007-component-selection-and-storage.md).
