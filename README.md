# Presswerk

**Keep track of your vinyl preorders.** Presswerk (German for "pressing plant", pronounced /ˈpʁɛsˌvɛʁk/) is a small, self-hosted app for one person. It requires no login or external services and stores your records in a local SQLite database.

<p>
  <img src="docs/screenshots/dashboard.png" alt="Phoenix version of the Presswerk dashboard with preorder counts and open preorders grouped by release month" width="960">
  <br><em>Dashboard from the Phoenix release.</em>
</p>

## Features

- Create, edit, and delete preorders with artist, album, shop, order and release dates, price, links, and notes
- Track statuses: preordered, shipped, received, or cancelled
- View status counts and open preorders grouped by release month on the dashboard
- Search by artist or album, filter by status, and sort by release date or artist

The UI supports English (default) and German. Switch languages in the footer; your choice is stored in your browser session. Presswerk uses Java 25, Micronaut, GraphQL, SQLite, and Vue. The web UI requires JavaScript. Micronaut serves the built UI and API from the same application.

## Screenshots

These screenshots show the Phoenix release. The Java version has a different layout.

| Preorders on desktop                                                                                                                    | Preorders on mobile                                                                                                                    |
|:----------------------------------------------------------------------------------------------------------------------------------------|:---------------------------------------------------------------------------------------------------------------------------------------|
| <img src="docs/screenshots/preorders.png" alt="Desktop preorder list with search, status filter, and release-date sorting" width="800"> | <img src="docs/screenshots/preorders-mobile.png" alt="Mobile preorder list with stacked filters and compact record cards" width="260"> |

## Local development

Install [mise](https://mise.jdx.dev) and Git, then run from the project directory:

```sh
mise install
mise run setup
```

`mise run setup` installs dependencies and configures the local Git hooks. Rerun it after the npm lockfile changes.

Start Micronaut in the first terminal:

```sh
mise run dev:backend
```

Start Vite in a second terminal:

```sh
mise run dev:frontend
```

Open <http://127.0.0.1:5173>.

Vue and CSS changes update as you save; Vite forwards API requests to Micronaut. Restart the backend task after changes to Java. Set `VITE_PORT` on the frontend task if port 5173 is occupied, or set `PORT` on both tasks to use a different backend port.

The backend creates `presswerk-java.db` at first startup. Set `DATABASE_PATH` on the backend task to use another file. Back up an existing database before pointing the app at it, since startup runs pending migrations.

To try the built UI without Vite's development server:

1. Build the SPA with `mise exec -- npm --prefix frontend run build:spa`.
2. Start the backend with `mise run dev:backend`. If the backend was already running before the first SPA build, restart it after the build. Micronaut can remember a missing asset directory and keep returning `404` for JavaScript and CSS until it restarts.
3. Open <http://127.0.0.1:4000>.

npm writes the SPA to `frontend/dist/`, which Micronaut serves separately from the Gradle distribution in `build/install/presswerk/`. Docker includes both builds in one image.

## Configuration

Set these environment variables to override the Micronaut defaults:

| Environment variable | Default | Description |
|:---------------------|:--------|:------------|
| `PRESSWERK_DEFAULT_LOCALE` | `en` | Default UI language (`en` or `de`). The footer language switcher still overrides it for the browser session. |
| `PRESSWERK_CURRENCY` | `EUR` | Currency label shown with prices and in the form (e.g. `USD`). Prices are not converted. |
| `PRESSWERK_FRONTEND_DIST_DIRECTORY` | `frontend/dist` in the working directory | Directory containing the built SPA. The Docker image sets this to `/app/spa`. |

For example, run `PRESSWERK_DEFAULT_LOCALE=de PRESSWERK_CURRENCY=USD mise run dev:backend`.

## GraphQL clients

1. Send `GET /client-config` on the same origin. Keep the `PRESSWERK_SESSION` cookie set by the server.
   The JSON response contains `graphqlPath` (default `/graphql`), `csrfToken`, `language` (`en` or `de`),
   and `currency` (the configured display label). The response is session-specific and sent with `Cache-Control: no-store`.
2. Send queries and mutations as `POST` requests to `graphqlPath` with `Content-Type: application/json`,
   `X-CSRF-Token: <csrfToken>`, and the same session cookie. Use a JSON body with `query` and optional `variables`.
   Browsers send the cookie with same-origin `fetch`; other clients should use a cookie jar.

If `Sec-Fetch-Site` is present, GraphQL accepts only `same-origin` or `none`. A missing or mismatched
session token returns `403`. Fetch `/client-config` again to initialize a new session if it has expired.

## Run with Docker

### Docker Compose

Start the app with `docker compose up -d --build` and open <http://localhost:4000>. The SQLite database stays at `/data/presswerk.db` in the `presswerk-data` Docker volume. Flyway initializes empty volumes and applies pending migrations at startup.

When upgrading an existing installation, back up the volume and reuse it. Flyway can upgrade all four Phoenix schema versions directly.

To customize the language or currency, add environment variables to the `presswerk` service in `docker-compose.yml`:

```yaml
services:
  presswerk:
    environment:
      PRESSWERK_DEFAULT_LOCALE: de
      PRESSWERK_CURRENCY: USD
```

**Note:** Presswerk has no login. The default Docker configuration publishes port 4000, so do not expose an instance with personal data to the internet without access protection.

### Published image

The workflow publishes images to GitHub Container Registry (GHCR) as `ghcr.io/pklink/presswerk` for `linux/amd64` and `linux/arm64`. Builds from `main` use `dev`; version tags publish both `vX.Y.Z` and `latest`.

To run this checkout, [build the image with Docker Compose](#docker-compose). For the older Phoenix releases, use their version-specific instructions. To run a published Java release, replace `vX.Y.Z` below with its tag:

```sh
docker run -d --name presswerk \
  -p 4000:4000 \
  -v presswerk-data:/data \
  ghcr.io/pklink/presswerk:vX.Y.Z
```

To customize the language or currency, add `-e PRESSWERK_DEFAULT_LOCALE=de -e PRESSWERK_CURRENCY=USD`.

## Development and contributing

To run tests and checks:

```sh
mise run check
```

After `mise run setup`, install Playwright's Chromium once and run the browser smoke suite:

```sh
mise exec -- npm --prefix frontend exec -- playwright install chromium
mise run browser
```

The suite builds the SPA with npm and starts the Gradle distribution on `127.0.0.1:4180` with a temporary SQLite database. CI runs both checks before building the image.

Bug reports and suggestions are welcome. To contribute code, fork the repository, create a branch, run the checks above, and open a pull request with a short description. Please keep the app simple and single-user, and support both UI languages.

For a compatibility check on an existing Phoenix database with at least one preorder, run `mise exec -- ./gradlew check -PphoenixDb=/path/to/presswerk.db`. The test snapshots the source database read-only and writes only to the copy.

Add new database changes as versioned SQL migrations in `src/main/resources/db/migration`. Keep applied migrations unchanged so Flyway can validate their checksums.

UI strings live in `src/main/resources/messages.properties` and `messages_de.properties`. Add new strings to both bundles.

To prepare a release, run `mise run release -- patch` (or `minor` / `major`) with a clean working tree. The task checks the project, commits and tags the release (e.g. `v0.1.1`), then commits the next development version (`0.1.2-dev`). It does not push; push the commits and tag when ready.

**AI disclosure:** A large part of the code in this project is AI-generated.

## License

Presswerk is licensed under the [MIT License](LICENSE).
