# Changelog

## Unreleased

- Track orders for Vinyl, CD, SACD, Cassette, and MiniDisc. Existing orders are shown as Vinyl and can be edited.
- Remove the SQLite import tooling. If you still use SQLite, upgrade in this order:
  1. Stop the old app and start `v0.12.0` with the [split Compose deployment](https://github.com/pklink/presswerk/blob/v0.12.0/docker-compose.yml). Keep the Compose project name so `backend` mounts the existing `presswerk-data` volume at `/data`. Phoenix installations can skip `v0.6.0`; remove the old `presswerk.json` mount and `PRESSWERK_CONFIG`. Set your language and currency in **Settings** instead of using the old configuration or overrides.
  2. Run the import from a `v0.13.0` checkout using the [v0.13.0 import instructions](https://github.com/pklink/presswerk/blob/v0.13.0/docs/migrate-to-postgresql.md). Verify your orders and settings in PostgreSQL. Replace numeric order bookmarks and stored IDs with the assigned UUIDv7 IDs.
  3. Upgrade to the current release using the same PostgreSQL database. If you already use PostgreSQL, you can skip straight to this step.
- Simplify order details: move the ID below the order data, place Edit and a menu for Delete by the title, and highlight the next status action.
- Keep the order list search when returning within the app, restore filters and sorting when reopening the list, and manage or reset them from one menu. Give search the full width on mobile.

## [0.13.0](https://github.com/pklink/presswerk/releases/tag/v0.13.0) - 2026-12-29

- Store orders and settings in PostgreSQL 19. Existing SQLite installations must follow the [v0.13.0 import instructions](https://github.com/pklink/presswerk/blob/v0.13.0/docs/migrate-to-postgresql.md) to carry their data forward.
- Track multiple orders for the same album, with or without an artist. Show the order ID on the details and delete confirmation pages, and include any notes in the delete confirmation.
- Use UUIDv7 IDs for existing, imported, and new orders. Old numeric order URLs return HTTP 404. GraphQL clients must use the new IDs; the `DUPLICATE` error code has been removed.
- Align dashboard counts when labels wrap on narrow screens.
- Use a subtler full-row highlight in the Orders list and underline album titles when hovered directly or focused with the keyboard.

## [0.12.0](https://github.com/pklink/presswerk/releases/tag/v0.12.0) - 2026-12-29

- Introduce the Record Archive design with a desktop sidebar, mobile bottom navigation, and Light, Dark, and System appearance modes saved per browser.
- Streamline the Orders list with cover thumbnails, placeholders for unavailable covers, and a single menu for status and order type filters.
- Redesign the dashboard, order details, editor, and Settings. Group related editor fields and show successful changes in brief notifications.

## [0.11.0](https://github.com/pklink/presswerk/releases/tag/v0.11.0) - 2026-12-29

- Track regular vinyl orders and preorders with a separate preorder flag. Add an order-type filter and show open orders with release dates on the dashboard, including past releases.
- Migrate SQLite preorders to orders, preserving IDs, marking existing records as preorders, and converting `PREORDERED` to `ORDERED`. Redirect legacy `/preorders` URLs to `/orders` and map the old status filter.
- Replace preorder-specific GraphQL fields and types with order equivalents. `deleteOrder` returns `OrderDeleteResult` and succeeds if the order is already absent.
- Move SQLite persistence to Micronaut Data JDBC, organize the backend into order and settings modules, and enforce hexagonal architecture with jMolecules tests.
- Run Gradle and browser checks in parallel under the required `check` job, and build release images on pushes.

## [0.10.1](https://github.com/pklink/presswerk/releases/tag/v0.10.1) - 2026-12-28

- Keep the selected status when editing a preorder so status changes can be saved.

## [0.10.0](https://github.com/pklink/presswerk/releases/tag/v0.10.0) - 2026-12-27

- Add a Settings page for the installation-wide UI language and display currency. Flyway initializes SQLite settings to English and EUR without changing stored prices. Remove the footer language selector and the `VITE_DEFAULT_LANGUAGES` and `VITE_DEFAULT_CURRENCY` build settings.
- Return saved settings from GraphQL `clientConfig` without `default` arguments, and add `saveClientConfig` with per-setting version checks.
- Allow multiple preorder status filters in the list and preserve them in the URL. Default to Preordered and Shipped when no status is selected.
- Return `NOT_FOUND` for non-numeric GraphQL preorder IDs instead of a parsing error.
- Move UI translation bundles into the frontend, rename the GraphQL schema resource to `schema.graphqls`, use explicit Java types in application and test code, and organize tests with Arrange–Act–Assert.
- Move the version bump to `mise-tasks/release` and update OpenCode `/release` to recommend a bump and ask before proceeding.

## [0.9.1](https://github.com/pklink/presswerk/releases/tag/v0.9.1) - 2026-12-27

- Support HTTPS reverse proxies via `PRESSWERK_PUBLIC_ORIGIN` while retaining same-origin checks for browser requests to `/graphql`.
- Move the release workflow to the OpenCode `/release` command, omit `main` from Git cleanup reports, and set the GitHub issue planning status to `In progress` when implementation starts.

## [0.9.0](https://github.com/pklink/presswerk/releases/tag/v0.9.0) - 2026-12-27

- Show the Presswerk version in the footer and remember the selected language across browser sessions.
- Serve GraphiQL at `/graphiql` with schema documentation and autocomplete. Update the frontend GraphQL dependency to v17.
- Fix the API endpoint at `/graphql` and remove `/client-config`, `/locale`, server-side sessions, and CSRF tokens. Keep same-origin checks for browser requests.
- Initialize the frontend with the GraphQL `clientConfig` query. Move default languages and display currency to the frontend build settings `VITE_DEFAULT_LANGUAGES` and `VITE_DEFAULT_CURRENCY`.
- Add OpenCode workflows for branch creation, issue implementation, focused commits, and Git branch and worktree cleanup.

## [0.8.0](https://github.com/pklink/presswerk/releases/tag/v0.8.0) - 2026-12-26

- Split the Docker deployment into `presswerk-frontend` and `presswerk-backend` images with matching GHCR tags. Caddy serves the Vue build on port `4000` and proxies `/graphql`, `/client-config`, and `/locale` to Micronaut.
- Serve known Vue routes on direct navigation and reload. Unknown page URLs return HTTP `404` and render a localized not-found page; missing assets return HTTP `404` without loading the app.
- Run the Playwright smoke tests against the Docker Compose stack to cover routing and API forwarding through Caddy.

## [0.7.0](https://github.com/pklink/presswerk/releases/tag/v0.7.0) - 2026-12-26

- Replaced the Thymeleaf UI with a Vue 3 single-page app served by Micronaut. The web UI now requires JavaScript.
- Switch between English and German without reloading the page or losing unsaved form edits.
- Keep list search, filters, and sorting in the URL, avoid adding history entries while typing, and restore the list scroll position when navigating back.
- Added `GET /client-config` for GraphQL client setup and `validatePreorder` for validation without saving.
- Split frontend and backend development tasks, added Playwright smoke tests in CI, and updated Node.js to 26, Vue Router to 5, and Gradle to 9.9.4.

## [0.6.0](https://github.com/pklink/presswerk/releases/tag/v0.6.0) - 2026-12-24

- Replaced the Phoenix application with Java 25, Micronaut, Thymeleaf, and GraphQL, keeping the same pages, URLs, English and German UI, and HTML forms that work without JavaScript.
- Existing SQLite databases upgrade directly on startup with Flyway; running Phoenix first is not required. Keep and reuse the existing Docker volume.
- Replaced the optional `presswerk.json` config file and `PRESSWERK_CONFIG` with the `PRESSWERK_DEFAULT_LOCALE` and `PRESSWERK_CURRENCY` environment variables (breaking change).
- Added optimistic locking via `preorders.version`: a stale edit from another tab is rejected with a conflict notice and keeps the draft instead of overwriting newer changes.
- Ships the Java app as a multi-architecture Docker image (`linux/amd64`, `linux/arm64`).

## [0.5.1](https://github.com/pklink/presswerk/releases/tag/v0.5.1) - 2026-12-04

- Reject preorder prices of 1,000,000,000 or more with a validation error.
- Treat invalid preorder status filters as unfiltered instead of raising an error.
- Validate the configured default locale and log warnings for invalid locale and currency values.
- Clarify that the dashboard groups open preorders by release month, including past dates.
- Update Erlang/OTP to 29.1.3 and refresh dependencies, including Phoenix, LiveView, Ecto, Gettext, and daisyUI.
- Update contributor workflows for local PR checks and GitHub issue types.

## [0.5.0](https://github.com/pklink/presswerk/releases/tag/v0.5.0) - 2026-11-19

- Added quick status actions to preorder details, with validated transitions and protection against stale updates.
- Improved the mobile layout of preorder actions.
- Fixed the vinyl cover placeholder for missing or empty cover URLs.
- Updated Elixir to 1.20.5, OTP to 29.1.2, and daisyUI to 5.8.1.
- Added multi-architecture container builds to pull request checks.
- Simplified development tasks and updated OpenCode tooling and contributor workflows.

## [0.4.0](https://github.com/pklink/presswerk/releases/tag/v0.4.0) - 2026-10-11

- Added optional decimal prices to preorders, including a database migration, non-negative two-decimal-place validation, form input, and localized detail-page formatting.
- Added an optional startup JSON configuration file with a configurable default UI language (`en` or `de`, default `en`). The file path can be overridden with `PRESSWERK_CONFIG` and defaults to `/config/presswerk.json` in Docker.
- Added a configurable display currency for all prices, defaulting to EUR, without currency conversion.
- Documented configuration file setup and Docker mounts, and expanded module and function documentation.

## [0.3.2](https://github.com/pklink/presswerk/releases/tag/v0.3.2) - 2026-10-10

- Added a 180×180 PNG Apple touch icon and linked it in the root layout for iPhone home screen bookmarks.

## [0.3.1](https://github.com/pklink/presswerk/releases/tag/v0.3.1) - 2026-10-10

- Fixed favicon delivery in production builds by moving it under `/images/` and updating the icon link.
- Compacted the footer layout and aligned the language selector, retaining accessible labels and the no-JavaScript submit button.

## [0.3.0](https://github.com/pklink/presswerk/releases/tag/v0.3.0) - 2026-10-04

- Added artist and shop suggestions to the preorder form, built from existing records and rendered with native `datalist` inputs.
- Added a GitHub repository link to the footer, above the version.
- Updated the Docker image to Elixir 1.20.4 on OTP 29.1.1, matching the CI toolchain.
- Ran `mix precommit` on pull requests and published Docker images only after the checks pass.
- Fixed flaky test runs by serializing the SQLite-backed test cases.
- Updated dependencies: gettext 1.0.2, dns_cluster 0.3.1, daisyui 5.7.47, and phoenix_live_dashboard 0.9.1.
- Added Renovate for automated dependency updates.

## [0.2.1](https://github.com/pklink/presswerk/releases/tag/v0.2.1) - 2026-10-04

- Made preorder artists optional. Blank artists are stored as NULL, and the database migration preserves artist-and-album uniqueness for artistless records.
- Updated preorder lists, detail pages, and the dashboard to display records without an artist.
- Run database migrations before starting the development server with `mise run dev`.

## [0.2.0](https://github.com/pklink/presswerk/releases/tag/v0.2.0) - 2026-10-03

- Added separate article and order URLs for preorders, with English and German labels.
- Renamed the existing link field to article URL. A database migration preserves existing links and adds the order URL field.

## [0.1.2](https://github.com/pklink/presswerk/releases/tag/v0.1.2) - 2026-10-03

- Fixed the version shown in the footer when starting the development server with `mise run dev`.
- Tagged Docker images from `main` as `dev` and release images as `latest` and `vX.Y.Z`.
- Added dashboard and preorder list screenshots to the README.

## [0.1.1](https://github.com/pklink/presswerk/releases/tag/v0.1.1) - 2026-10-03

- Released the single-user vinyl preorder tracker with a dashboard, search, filters, and sorting.
- Added mobile-friendly views and English and German localization.
- Added Docker deployment and multi-architecture images for `linux/amd64` and `linux/arm64`.
