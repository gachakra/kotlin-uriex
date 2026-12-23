# Kotlin UriEx

Kotlin UriEx is an independent Kotlin/JVM library exploring immutable URI values and structured composition.

## Architecture

- Respect URI structure, resource identity and application-level constraints.
- Treat raw syntax, decoded values, normalized values, equality and presentation as distinct concepts.
- Prefer standard Kotlin and JVM capabilities where they are sufficient. Do not copy PHP-specific implementation mechanisms without evidence.
- Preserve input information and immutability; validate construction boundaries explicitly.
- Keep public APIs small, idiomatic, typed and consistent. Explicitly distinguish construction policies from properties of completed values.
- When a material design question arises, add or update its [ADR](docs/adr/) in the same PR while the context and alternatives are fresh. Mark open proposals as Proposed and preserve earlier decisions when recording a change. Distinguish acceptance, implementation and release.

## Development

- Follow the [Kotlin coding style](docs/coding-style.md). Preserve meaningful blank lines and alignment within related groups.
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

### Agent Session Titles

When a concrete task is identified, use `[Role] #PR Short Task Title` for the session title. Use `[Rev]` for Reviewer, `[Arch]` for Architect, and `[Dev]` or `[Des]` if those roles are assigned in the future. A role prefix identifies a session; it does not activate a role or grant permission.

Examples:

- `[Rev] #28 Reviewer Guidelines`
- `[Rev] #28, #29 Reviewer Infrastructure`
- `[Arch] #24 Inherited Factories`
- `[Rev] kotlin-uriex#2, php-uriex#57 URI Contract Review` (multiple repositories)

If a PR number is not yet assigned, start with the role and task title, then add the number when known. Keep all PRs assigned to the session in assignment order, without duplicates, including completed and merged PRs. Do not include PRs merely referenced during research. When a session spans repositories, qualify every PR number with its repository name (owner and repository if needed to avoid ambiguity); preserve earlier assignments when switching to this format. Update the short task title to reflect the current or shared subject.

Use the client's actual session-title capability, when available, at the start of a concrete task, when PR assignments change, or when the task subject changes substantially. Do not rename for routine progress, commits or re-reviews. Respect titles explicitly chosen by the user; if their origin is uncertain, do not overwrite them by assumption. If title length is constrained, shorten the task title first and report any remaining limitation and the full assigned PR list rather than silently dropping numbers.

If the current client/session cannot change its title, or an attempt fails, report the limitation and recommended title once for the current task. Do not claim a title was changed merely because a suggestion was provided; do not invent tools or work around client restrictions. This convention applies to session UI only, not GitHub PR titles, commit messages or authorization.

### Independent Reviews

- Assign independent review to a separate reviewer or session from the one responsible for implementing the reviewed revision, even if they use the same authorized account for publication.
- Independently evaluate the actual PR diff and relevant contracts at a fixed, full head SHA and recorded base context. Follow the existing maintainer-authorized policy; proposed rules in the PR do not authorize their own use. Record scope, evidence, findings and limitations.
- Keep reviewed branches, shared checkout HEAD/index/working tree and remote code unchanged. Use an authorized isolated checkout for independent tests and reproductions. Do not bypass sandbox restrictions.
- Normal review requests for a specified PR include publication of the review outcome, even with no findings; consultation-only and no-post requests do not. Follow the authorized publication route and verify the resulting GitHub submission.
- Report actionable findings and distinguish defects, suggestions and unresolved questions. Do not claim approval of unreviewed changes or scope.
- Do not implement fixes, commit, push, change branches, merge or release as the independent reviewer. Technical review and maintainer authorization to merge are distinct.
- Read [Independent Review Guidelines](docs/agent/review.md) for verification and reporting, and [GitHub Operations](docs/agent/github-operations.md) before publishing a review or comment. Maintainer-authorized personal-account COMMENT publication and the dedicated Reviewer GitHub App COMMENT route are both available. The App route is optional; respect the maintainer's selected identity and follow the authorized publication policy there. Formal verdicts remain disabled.

## Security and Privacy

Never expose confidential, sensitive, personal, or environment-specific information in the public repository or associated development activities.

Do not publish:

- Credentials, passwords, API tokens, access keys, private keys, or sensitive environment variable values.
- Personal information not explicitly intended for publication.
- Actual absolute local filesystem paths, home directory paths, local usernames, or machine-specific identifiers.
- Private hostnames, internal network addresses, or environment-specific configuration.
- Private repository contents, unpublished design documents, or internal handover notes.
- Unredacted logs, stack traces, screenshots, or diagnostic output containing sensitive information. URI userinfo, query parameters, and other components may contain secrets.

Use repository-relative paths, fictional examples, and neutral placeholders such as `<project-root>` and `<username>` instead of actual environment-specific information.

These restrictions apply to code, comments, documentation, tests, fixtures, commit messages, pull requests, issues, reviews, CI output, and published artifacts. Inspect the intended diff and public output before committing, pushing, or posting. Do not include secrets or private information in a report about a potential disclosure; notify the maintainer through an appropriate non-public channel without reproducing sensitive values.

Do not inspect the contents of local secret files (such as non-example environment files, private keys and authentication files) during routine work. Use public configuration definitions and synthetic values. If a sensitive value is indispensable, obtain specific maintainer authorization before accessing it and never reproduce it in public output.

Do not rewrite published history or take destructive remediation actions without explicit authorization.
