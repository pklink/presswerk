# Presswerk

Personal web app for tracking vinyl preorders (single user, no login). The Java app uses Micronaut, GraphQL, and SQLite. The web UI is migrating from Thymeleaf to Vue 3, Vite, and Vue Router; Micronaut will serve the built SPA in the same deployment. UI supports English (default) and German; everything written to files is English, except localizations.

## Project-specific

- **Scope:** Keep the single-user app simple: no auth, roles, multi-tenancy, background jobs, external APIs or extra service layers.
- **Status:** Define statuses in `Preorder.Status`, translate labels in the message bundles. "Open" = `PREORDERED` or `SHIPPED`.
- **Duplicates:** `artist + album` is unique and case-sensitive. The SQLite index enforces uniqueness; shared validation reports the error to the UI.
- **Index page:** Keep search, status and sorting in the URL (`q`, `status`, `sort`). The data set is small.
- **UI:** Use the dedicated delete confirmation page. JavaScript is required for the SPA; keep the UI usable on mobile and desktop. Use the existing GraphQL API and initialize the client with `GET /client-config`. daisyUI for basic components (`btn`, `badge`, `table`, `input`), Tailwind for the rest. Amber accent color, subtle vinyl motif (`.vinyl` in `assets/css/app.css`), no kitschy retro look.
- **Tests:** Run integration tests against temporary SQLite databases. Give new templates unique DOM IDs for HTTP and browser checks.
- **Workflow:** `mise run setup` for local developer setup; run `mise run check` (`./gradlew check`) before finishing.
- **Commits & PRs:** Conventional Commits. No commit body; concise PR descriptions.
- **Renovate branches:** When working on a Renovate branch, add the `stop-updating` label to its pull request.
- **Frontend:** Reuse Vue components, legacy Thymeleaf fragments while they are still in use, and Heroicons. Keep Tailwind v4 imports; no `@apply`, third-party scripts or inline scripts.

## Review guidelines

- Read the surrounding code, callers, called functions, and tests before reporting a finding.
- Focus on actionable bugs, data loss, and race conditions, not style.
- This is a single-user app, but concurrent browser tabs are realistic.
- Report only findings with a concrete triggering scenario and observable impact.
- Write findings in English. Include the affected file and function, reproduction steps with observable results, and user-visible impact.
- Explain why existing safeguards do not prevent the issue where relevant.
