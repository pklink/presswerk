# Presswerk migration plan: Java and Micronaut

## Goal

Replace Phoenix and LiveView with Java 25 LTS, Micronaut, and Gradle. Use Micronaut Views with Thymeleaf for initial page rendering and GraphQL for interactive reads and writes. Keep the existing SQLite file, page URLs, English and German UI, and responsive Tailwind/daisyUI design.

Presswerk remains a single-user application. GraphQL serves the built-in UI on the same origin. HTML controllers and GraphQL resolvers call the same application logic, so server-rendered pages do not need to make HTTP requests to GraphQL.

**Estimated effort:** 5–8 working days for a complete replacement. Verify SQLite compatibility before committing to an in-place upgrade.

## Phase 1: Set up Gradle and verify SQLite compatibility

- Set up Micronaut, the Gradle Wrapper, Micronaut Views, Micronaut GraphQL, and SQLite JDBC. Use Gradle to run the existing Tailwind/daisyUI build and package the generated assets.
- Remove the Phoenix-generated CSS import and supply daisyUI and Heroicons independently of Mix.
- On a copy of an existing Phoenix database, read a preorder through GraphQL, update it, and insert a new preorder. Reopen the file in Java and verify both records. Check IDs, nullable fields, dates, UTC timestamps, status values, and prices mapped to `BigDecimal`.
- Preserve the case-sensitive unique index for artist and album, including the rule that two identical album names with no artist count as a duplicate. Keep the existing storage formats.
- Derive the SQL schema for new installations from the current database schema. Validate existing databases on startup.

**Acceptance:** Java can read existing records and persist edits and inserts in the same SQLite file. From a clean checkout without a Mix build, Gradle packages assets that render a styled daisyUI button and a Heroicon.

Run the Java app with `mise install` and `mise exec -- ./gradlew run`.
Open `http://127.0.0.1:4000/` for the Java app. The Java server defaults to
`presswerk-java.db`; use `DATABASE_PATH` to select a copy of an existing database.
Use `PORT` if Phoenix is already running on port 4000. The Java app listens on
loopback. GraphQL accepts JSON POSTs at `/graphql`. Send the session cookie and
the `X-CSRF-Token` from the HTML page's `csrf-token` meta tag.

Run `mise exec -- ./gradlew check -PphoenixDb=/absolute/path/to/presswerk.db`
to verify an existing database with at least one preorder. The test takes a
SQLite snapshot, edits and inserts records through GraphQL, then restarts Java
and reads both records back. The source database is opened read-only. Without
`-PphoenixDb`, the checks use the checked-in Phoenix schema fixture and a fresh
database.

## Phase 2: Implement preorder behavior and GraphQL

- Add queries for `preorder(id)`, `preorders(q, status, sort)`, and `dashboard`. Preserve search and sort behavior, status counts, and grouping open preorders by release month.
- Add `createPreorder`, `updatePreorder`, `deletePreorder`, and `quickUpdateStatus` mutations. Return validation and duplicate errors with a field and error code so the UI can translate them.
- Add a read-only `validatePreorder` query for inline feedback. Reuse the create and update field rules and return the same field and error codes without saving the draft.
- Enforce the allowed quick status transitions and compare the expected current status in the same SQL update. Return a conflict when the status has changed since the page was loaded.

**Acceptance:** Integration tests cover the queries and mutations against SQLite, including duplicates without an artist, price validation, missing release dates, and a stale status update from a second tab.

## Phase 3: Make the UI usable without JavaScript

- Render the dashboard, list, detail, and form pages with Thymeleaf at their existing URLs. Keep `q`, `status`, and `sort` in the URL so filtered views remain linkable. Update Tailwind's source paths to scan the new templates.
- Port the Gettext messages to English and German message bundles. Preserve the configured `default_locale`, the footer language switcher, and the session preference. Keep active filters when changing languages.
- Load `currency` from the existing JSON configuration, including the `PRESSWERK_CONFIG` override. Use it for both price display and the form label; default to `EUR`.
- Use server-rendered forms for search, filters, and writes. Protect writes against CSRF and require confirmation before deleting a preorder.
- Port the existing workflow tests to JUnit and Micronaut Test. Verify desktop and mobile layouts in a browser.

**Acceptance:** With JavaScript disabled, users can search, filter, create, edit, and delete preorders at the existing URLs in both languages on desktop and mobile. Switching languages keeps active filters.

- Set `currency` to `USD` in a file selected via `PRESSWERK_CONFIG`. Verify that the detail page shows the amount in USD and the edit form labels the price field in USD.

The Java app reads `config/presswerk.json` by default, using `en` and `EUR` if
the file is absent. Deletion uses a dedicated confirmation page so the workflow
also works with JavaScript disabled.

## Phase 4: Add interactive behavior

- Add a small local JavaScript module for live search, inline feedback through `validatePreorder`, and GraphQL writes. Keep CSRF protection and delete confirmation on the interactive path.

**Acceptance:** Browser checks cover both search ordering and validation without saving:

- Type two searches in succession. If the first response arrives last, the results must still match the second search.
- Edit a saved price to have three decimal places. Verify that an inline error appears before submission, then leave without saving and reopen the record. The original price must still be present.

## Phase 5: Update delivery and switch over

- Keep `mise run setup`, `mise run dev`, and `mise run check`; use `./gradlew check` as the build verification command. Update the release task, Docker build, and GitHub Actions. Keep GHCR publishing and both `linux/amd64` and `linux/arm64` images.
- Rehearse the upgrade with a copy of the Docker volume. For the live upgrade, stop Phoenix, back up the volume, and start Micronaut with the same volume and port `4000`. Read an existing record, save a change, and restart the container to verify persistence.
- Run schema migrations with Flyway. Verify the Phoenix schema and migration history before setting a Flyway baseline. Apply any missing migrations in Java so older Phoenix databases can be upgraded without starting Phoenix again.

**Acceptance:** The Java image starts with the existing volume, shows the existing preorders, and retains changes across a restart.
