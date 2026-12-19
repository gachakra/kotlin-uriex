# ADR 0001 — Kotlin JVM Project Foundation

- Status: Accepted
- Date: 2026-12-20

## Context

PHP UriEx establishes a design vocabulary around URI structure and immutable component composition. Kotlin UriEx is a separate Kotlin/JVM implementation of that design philosophy, not a replacement for PHP UriEx. It is a new public project without legacy JVM compatibility requirements.

## Decision

- Use Kotlin/JVM with JDK 25 as both the minimum runtime and compilation target.
- Use Gradle Kotlin DSL and a version-pinned Gradle Wrapper.
- Begin with one library project under the package `dev.notonza.uriex`, using the planned Maven coordinates `dev.notonza:uriex`.
- License the project under MIT.
- Keep `main` and `develop` as distinct release and development branches.

## Alternatives

- JDK 21 LTS would broaden support for existing JVM installations. We are not requiring that compatibility at initial development.
- A non-LTS JDK would provide newer platform features but require more frequent upgrades. JDK 25 provides an appropriate LTS baseline.
- Kotlin Multiplatform or multiple modules may be worth considering later; neither is necessary to establish a coherent JVM URI API.

## Consequences

Consumers require Java 25 or later. The library can use current JVM capabilities without implementing compatibility workarounds for older runtimes. Kotlin and Gradle upgrades should be evaluated against the selected toolchain.

Maven Central account verification, publication and release versioning are deferred. Native URI contracts and the library's internal representation remain undecided pending behavior probes.
