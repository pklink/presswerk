# Presswerk

Personal web app for tracking vinyl orders (single user, no login). The Java backend uses Micronaut, GraphQL, and PostgreSQL. In Docker Compose, Caddy serves the Vue 3, Vite, and Vue Router SPA and forwards API requests to Micronaut. UI supports English (default) and German; everything written to files is English, except localizations.

## Product rules

- **Scope:** Single user. No auth, roles, multi-tenancy, background jobs, or external APIs.
- **Status:** Define statuses in `Order.Status`, translate labels in the message bundles. "Open" = `ORDERED` or `SHIPPED`, regardless of preorder classification.
- **Duplicates:** `artist + album` is unique and case-sensitive. The PostgreSQL index enforces uniqueness; shared validation reports the error to the UI.

## Backend

- **Java:** Use explicit types instead of `var`.
- **Database:** Add versioned Flyway SQL migrations in `src/main/resources/db/migration/postgresql`. Keep applied migrations unchanged. The one-time SQLite import task lives in `mise-tasks/db`.

## Hexagonal architecture

- **Per feature** (`order`, `settings`): `application/port/in` for use-case interfaces, `application/port/out` for outgoing interfaces, `application/internal` for use-case logic.
- **Adapters:** `adapter/in/graphql` calls incoming ports; `adapter/out/postgresql` implements outgoing ports.
- **Wiring:** Micronaut factories in `configuration`. Skip pass-through services (see `ListOrders` in `OrderBeans`).
- **Boundaries:** No dependencies from `application` to `adapter` or `infrastructure`. Follow existing jMolecules annotations. See `ArchitectureTest`.
- **Example:** `CreateOrderDataFetcher` → `CreateOrder` (implemented by `CreateOrderService`) → `OrderStore`.

## Frontend

- **UI:** Use the dedicated delete confirmation page. Keep the JavaScript SPA usable on mobile and desktop. Give new screens stable, unique DOM IDs.
- **Index page:** Keep search, status, classification, and sorting in the URL (`q`, `status`, `kind`, `sort`). The data set is small.
- **API:** Use the existing GraphQL API. Initialize the client with `clientConfig`.
- **Localization:** Add UI strings to both `frontend/src/messages.properties` and `frontend/src/messages_de.properties`.
- **Styling:** Follow the [Record Archive design rules](frontend/DESIGN.md). Reuse Vue components, Heroicons, and daisyUI controls with semantic Record Archive tokens. Keep Tailwind v4 imports and avoid `@apply`.
- **Scripts:** No third-party or inline scripts.
- **Routing:** Keep the Caddy page matcher in sync with Vue Router. Serve the SPA with HTTP 200 on known navigation routes and HTTP 404 on unknown pages. Missing assets return HTTP 404 without the SPA.

## Tests

- **JUnit:** Use `// Arrange`, `// Act`, and `// Assert`. Test one scenario per method; parameterize input variants and keep dependent steps together. Use `@Tag("integration")` on integration test classes only.
- **Test databases:** Run integration and browser tests against isolated PostgreSQL databases. SQLite fixtures are used only to test imports.
- **GraphQL fixtures:** Keep fixtures per test under `src/test/resources/graphql/<TestClass>/<testMethod>/`. Name them by phase (`arrange`, `act`, `assert`), with a suffix if needed (e.g. `act-create-order.graphql`). Do not share fixtures across tests.

## Workflow

- **Commands:** `mise run setup` for local setup; `mise run browser` for the Playwright smoke suite.
- **Checks:** Run or rerun `mise run check` only after changes that could affect its result.
- **Changelog:** Summarize user-facing changes under `## Unreleased` in [CHANGELOG.md](CHANGELOG.md). Group related changes in one concise entry. See the [release command](.opencode/commands/release.md) for release preparation.
- **Commits & PRs:** Conventional Commits. One purpose per commit; split unrelated changes. No commit body; concise PR descriptions.
- **Branches:** Use `<type>/<short-slug>` or `<type>/<issue-number>-<short-slug>` for issue work. Use `feat` for features, `fix` for bugs, and `task` for technical work or when the type is unclear. Use a short English slug in kebab-case.
- **Renovate:** Add `stop-updating` to the PR when working on a Renovate branch.

## Review guidelines

- Read the surrounding code, callers, called functions, and tests before reporting a finding.
- Focus on actionable bugs, data loss, and race conditions, not style.
- This is a single-user app, but concurrent browser tabs are realistic.
- Report only findings with a concrete triggering scenario and observable impact.
- Write findings in English. Include the affected file and function, reproduction steps with observable results, and user-visible impact.
- Explain why existing safeguards do not prevent the issue where relevant.
