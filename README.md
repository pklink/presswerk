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

The UI supports English (default) and German. Switch languages in the footer; your choice is saved locally in your browser. Presswerk uses Java 25, Micronaut, GraphQL, SQLite, and Vue. The web UI requires JavaScript. In Docker, Caddy serves the built UI and forwards API requests to Micronaut.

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

To try the built UI without Vite's development server, [build the Docker images from this checkout](#build-from-source).

## Configuration

Set these variables when starting Vite or building the frontend:

| Frontend environment variable | Built-in default | Description |
|:------------------------------|:-----------------|:------------|
| `VITE_DEFAULT_LANGUAGES` | `en` | Comma-separated language codes in preference order (e.g. `de,en`). Vue uses the first language it supports (`en` or `de`). A language saved in the browser takes priority. |
| `VITE_DEFAULT_CURRENCY` | `EUR` | Currency label shown with prices and in the form (e.g. `USD`). Prices are not converted. |

With Docker Compose, these variables are build arguments for the frontend image; changing them requires rebuilding that image and has no effect on a published image.

## GraphQL clients

Open GraphiQL at <http://127.0.0.1:5173/graphiql> with both local development servers running,
or at <http://localhost:4000/graphiql> with the default Docker Compose configuration.
If you use a different host or port, add `/graphiql` to the address you use for Presswerk.
GraphiQL loads the running schema from the same-origin `/graphql` endpoint for documentation and autocomplete.

Send queries and mutations as `POST` requests to `/graphql` with `Content-Type: application/json`.
Use a JSON body with `query` and optional `variables`. No session cookie or CSRF token is required.
Browser requests must come from the same origin. If `Sec-Fetch-Site` is present, GraphQL accepts only `same-origin` or `none`.

The frontend supplies its settings in the `clientConfig` query:

```graphql
{
  clientConfig {
    preferredLanguages(default: ["en"])
    currency(default: "EUR")
  }
}
```

Each field returns its supplied `default`, or `null` if omitted. The backend does not configure or store these values.

## Run with Docker

### Run a published release

The workflow publishes `ghcr.io/pklink/presswerk-frontend` and `ghcr.io/pklink/presswerk-backend` for `linux/amd64` and `linux/arm64`. Both images receive the same release tag (`vX.Y.Z`) and `latest`. Builds from `main` use `dev`.

Download `docker-compose.yml` from the release you want to run. In the same directory, create a `.env` file and set `PRESSWERK_VERSION` to that release tag:

```dotenv
PRESSWERK_VERSION=vX.Y.Z
```

Run `docker compose pull` followed by `docker compose up -d --no-build`, then open <http://localhost:4000>. Only Caddy publishes a host port. It forwards `/graphql` over the Compose network. SQLite stays at `/data/presswerk.db` in the `presswerk-data` volume. Flyway initializes empty volumes and applies pending migrations at startup.

**Note:** Presswerk has no login. The default Docker configuration publishes port 4000, so do not expose an instance with personal data to the internet without access protection.

Behind an HTTPS reverse proxy, add `PRESSWERK_PUBLIC_ORIGIN=https://presswerk.example.com` to `.env`. Include the port if it's non-default, and omit any path or trailing slash.

### Build from source

From a full repository checkout, run `docker compose up -d --build --pull never` and open <http://localhost:4000>.

## Development and contributing

To run tests and checks:

```sh
mise run check
```

With Docker available, install Playwright's Chromium once after `mise run setup` and run the browser smoke suite:

```sh
mise exec -- npm --prefix frontend exec -- playwright install chromium
mise run browser
```

The suite builds both Docker images and starts a separate Compose project with Caddy on `127.0.0.1:4180` and a temporary SQLite volume. CI runs both checks before publishing the images.

Bug reports and suggestions are welcome. To contribute code, fork the repository, create a branch, run the checks above, and open a pull request with a short description. Please keep the app simple and single-user, and support both UI languages.

For a compatibility check on an existing Phoenix database with at least one preorder, run `mise exec -- ./gradlew check -PphoenixDb=/path/to/presswerk.db`. The test snapshots the source database read-only and writes only to the copy.

Add new database changes as versioned SQL migrations in `src/main/resources/db/migration`. Keep applied migrations unchanged so Flyway can validate their checksums.

UI strings live in `src/main/resources/messages.properties` and `messages_de.properties`. Add new strings to both bundles.

To prepare a release, run `mise run release -- patch` (or `minor` / `major`) with a clean working tree. The task checks the project, commits and tags the release (e.g. `v0.1.1`), then commits the next development version (`0.1.2-dev`). It does not push; push the commits and tag when ready.

**AI disclosure:** A large part of the code in this project is AI-generated.

## License

Presswerk is licensed under the [MIT License](LICENSE).
