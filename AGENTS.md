# Kotlin UriEx

Kotlin UriEx is an independent Kotlin/JVM library exploring immutable URI values and structured composition.

## Architecture

- Respect URI structure, resource identity and application-level constraints.
- Treat raw syntax, decoded values, normalized values, equality and presentation as distinct concepts.
- Prefer standard Kotlin and JVM capabilities where they are sufficient. Do not copy PHP-specific implementation mechanisms without evidence.
- Preserve input information and immutability; validate construction boundaries explicitly.
- Keep public APIs small, idiomatic, typed and consistent. Explicitly distinguish construction policies from properties of completed values.
- Record material decisions in `docs/adr/`. Distinguish proposed design, accepted decisions, implemented functionality and published releases.

## Development

- JDK 25 is the minimum runtime and compilation target. Use the checked-in Gradle Wrapper.
- Check relevant ADRs and tests before changing contracts. Keep implementation, KDoc, tests and examples aligned.
- Use synthetic inputs for URI behavior probes; no network access is required to inspect URI syntax.
- Keep public documentation, code comments, commit messages and PR descriptions in English.
- Run `./gradlew build` before reporting verification. Report failures, unavailable tests and independent review separately.
- No secrets, private project materials, workstation-specific files or generated build output may be committed. Do not expose credentials in logs or PRs.

## Git and review

- Use `develop` as the development base. Keep release integration to `main` separate.
- Make focused branches and meaningful commits. Preserve commit history using merge commits; do not squash, rebase merge or delete branches without explicit approval.
- Do not publish releases, change repository permissions, merge or edit README content beyond the owner's authorization.
- Independent review is separate from implementation and CI. Do not claim approval that has not been received.
