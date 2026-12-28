# Presswerk

Personal web app for tracking vinyl preorders (single user, no login). The Java backend uses Micronaut, GraphQL, and SQLite. In Docker Compose, Caddy serves the Vue 3, Vite, and Vue Router SPA and forwards API requests to Micronaut. UI supports English (default) and German; everything written to files is English, except localizations.

## Project-specific

- **Java:** Use explicit types instead of `var`.
- **Scope:** Single user. No auth, roles, multi-tenancy, background jobs, or external APIs.
- **Status:** Define statuses in `Preorder.Status`, translate labels in the message bundles. "Open" = `PREORDERED` or `SHIPPED`.
- **Duplicates:** `artist + album` is unique and case-sensitive. The SQLite index enforces uniqueness; shared validation reports the error to the UI.
- **Index page:** Keep search, status and sorting in the URL (`q`, `status`, `sort`). The data set is small.
- **UI:** Use the dedicated delete confirmation page. JavaScript is required for the SPA; keep the UI usable on mobile and desktop. Use the existing GraphQL API and initialize the client with the `clientConfig` query. daisyUI for basic components (`btn`, `badge`, `table`, `input`), Tailwind for the rest. Amber accent color, subtle vinyl motif (`.vinyl` in `frontend/css/app.css`), no kitschy retro look.
- **Tests:** Use `// Arrange`, `// Act`, and `// Assert` to mark test phases. Run integration and browser tests against temporary SQLite databases. Give new screens stable, unique DOM IDs. Run the Playwright smoke suite with `mise run browser`.
- **Test categories:** Use `@Tag("integration")` on JUnit integration test classes only.
- **Test scenarios:** Test one scenario per method. Parameterize input variants and keep dependent steps together.
- **GraphQL fixtures:** Keep fixtures per test under `src/test/resources/graphql/<TestClass>/<testMethod>/`. Name them by phase (`arrange`, `act`, `assert`), with a suffix if needed (e.g. `act-create-preorder.graphql`). Do not share fixtures across tests.
- **Workflow:** `mise run setup` for local developer setup; run `mise run check` (`./gradlew check`) before finishing.
- **Commits & PRs:** Conventional Commits. Keep each commit focused on one purpose. Split unrelated changes into separate commits. No commit body; concise PR descriptions.
- **Branch names:** Name new work branches `<type>/<short-slug>`, or `<type>/<issue-number>-<short-slug>` when the work belongs to a GitHub issue. Use `feat` for features, `fix` for bugs, and `task` for technical work or when the type is unclear. Use a short English slug in kebab-case.
- **Renovate branches:** When working on a Renovate branch, add the `stop-updating` label to its pull request.
- **Frontend:** Reuse Vue components and Heroicons. Keep Tailwind v4 imports; no `@apply`, third-party scripts or inline scripts. Keep the Caddy page matcher in sync with Vue Router. Serve the SPA with HTTP 200 on known navigation routes and with HTTP 404 on unknown pages. Missing assets return HTTP 404 without the SPA.

## Hexagonal architecture

- **Per feature** (`preorder`, `settings`): `application/port/in` for use-case interfaces, `application/port/out` for outgoing interfaces, `application/internal` for use-case logic.
- **Adapters:** `adapter/in/graphql` calls incoming ports; `adapter/out/sqlite` implements outgoing ports.
- **Wiring:** Micronaut factories in `configuration`. Skip pass-through services (see `ListPreorders` in `PreorderBeans`).
- **Boundaries:** No dependencies from `application` to `adapter` or `infrastructure`. Follow existing jMolecules annotations. See `ArchitectureTest`.
- **Example:** `CreatePreorderDataFetcher` → `CreatePreorder` (implemented by `CreatePreorderService`) → `PreorderStore`.

## Review guidelines

- Read the surrounding code, callers, called functions, and tests before reporting a finding.
- Focus on actionable bugs, data loss, and race conditions, not style.
- This is a single-user app, but concurrent browser tabs are realistic.
- Report only findings with a concrete triggering scenario and observable impact.
- Write findings in English. Include the affected file and function, reproduction steps with observable results, and user-visible impact.
- Explain why existing safeguards do not prevent the issue where relevant.
