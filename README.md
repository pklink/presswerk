# Presswerk

**Keep track of your music orders.** Presswerk (German for "pressing plant", pronounced /ˈpʁɛsˌvɛʁk/) is a small, self-hosted app for one person. It requires no login and stores your orders in PostgreSQL.

<p>
  <img src="docs/screenshots/order-dashboard.png" alt="Desktop dashboard with order counts and open orders by release month" width="960">
  <br><em>Order counts and the release overview.</em>
</p>

## Features

- Create, edit, and delete orders for vinyl, CD, SACD, cassette, and MiniDisc, with artist, album, shop, order and release dates, price, links, and notes
- Track delivery as ordered, shipped, received, or cancelled. New entries default to regular orders; mark an order as a preorder independently of its status or release date
- See order counts and all open orders (ordered or shipped) with a release date grouped by release month, including past releases
- Search by artist or album, filter by status or order type (all orders, preorders only, or regular orders only), and sort by release date or artist

- Change the interface language (English or German) and display currency in Settings.
- Light, Dark, and System are saved per browser. Choose them in Settings or the mobile gear menu.

Presswerk uses Java 25, Micronaut, GraphQL, PostgreSQL, and Vue. The web UI requires JavaScript. In Docker, Caddy serves the built UI and forwards API requests to Micronaut.

## Screenshots

| Orders on desktop | Orders on mobile |
|:------------------|:-----------------|
| <img src="docs/screenshots/orders.png" alt="Desktop order list with sidebar and search controls" width="800"> | <img src="docs/screenshots/orders-mobile.png" alt="Mobile order list with compact filters and bottom navigation" width="260"> |

## Local development

Install [mise](https://mise.jdx.dev) and Git, then run from the project directory:

```sh
mise install
mise run setup
```

`mise run setup` installs dependencies and configures the local Git hooks. Rerun it after the npm lockfile changes.

With Docker running, start the development database and Micronaut in the first terminal:

```sh
mise run dev:db
mise run dev:backend
```

Start Vite in a second terminal:

```sh
mise run dev:frontend
```

Open <http://127.0.0.1:5173>.

Vue and CSS changes update as you save; Vite forwards API requests to Micronaut. Restart the backend task after changes to Java. Set `VITE_PORT` on the frontend task if port 5173 is occupied, or set `PORT` on both tasks to use a different backend port.

`mise run dev:db` waits for PostgreSQL and reuses the same development database on later runs. Its port is available only on `127.0.0.1:5432`. If you set `PRESSWERK_DB_PASSWORD` in `.env`, pass the same password as `DATABASE_PASSWORD` to `dev:backend`. For a different PostgreSQL instance, skip `dev:db` and set `DATABASE_URL` (a JDBC URL), `DATABASE_USER`, and `DATABASE_PASSWORD` on `dev:backend`. Flyway initializes empty databases and applies pending migrations at startup.

To try the built UI without Vite's development server, [build the Docker images from this checkout](#build-from-source).

## Configuration

Presswerk starts with English and EUR. Changes saved in Settings apply across browsers using the same installation. Changing the currency does not convert stored prices.

## GraphQL clients

Open GraphiQL at <http://127.0.0.1:5173/graphiql> with both local development servers running,
or at <http://localhost:4000/graphiql> with the default Docker Compose configuration.
If you use a different host or port, add `/graphiql` to the address you use for Presswerk.
GraphiQL loads the running schema from the same-origin `/graphql` endpoint for documentation and autocomplete.

Send queries and mutations as `POST` requests to `/graphql` with `Content-Type: application/json`.
Use a JSON body with `query` and optional `variables`. No session cookie or CSRF token is required.
Browser requests must come from the same origin. If `Sec-Fetch-Site` is present, GraphQL accepts only `same-origin` or `none`.

The frontend loads the installation's settings with `clientConfig`:

```graphql
{
  clientConfig {
    preferredLanguages
    currency
    languageVersion
    currencyVersion
    availableCurrencies
  }
}
```

`saveClientConfig` takes only the settings to change. Provide each setting's new `value` and the `expectedVersion` returned by `clientConfig`. If any submitted version is stale, none of the changes are saved. `availableCurrencies` lists the ISO 4217 codes accepted when saving.

## Run with Docker

### Run a published release

The workflow publishes `ghcr.io/pklink/presswerk-frontend` and `ghcr.io/pklink/presswerk-backend` for `linux/amd64` and `linux/arm64`. Both images receive the same release tag (`vX.Y.Z`) and `latest`. Builds from `main` use `dev`.

Download `docker-compose.yml` from the release you want to run. In the same directory, create a `.env` file and set `PRESSWERK_VERSION` to that release tag:

```dotenv
PRESSWERK_VERSION=vX.Y.Z
```

Run `docker compose pull` followed by `docker compose up -d --no-build`, then open <http://localhost:4000>. Only Caddy publishes a host port. PostgreSQL uses the `presswerk-postgres` volume, and Flyway initializes the schema at backend startup. Set `PRESSWERK_DB_PASSWORD` in `.env` before first startup to use your own database password. Changing it later does not change the password already stored in PostgreSQL.

**Note:** Presswerk has no login. The default Docker configuration publishes port 4000, so do not expose an instance with personal data to the internet without access protection.

Behind an HTTPS reverse proxy, add `PRESSWERK_PUBLIC_ORIGIN=https://presswerk.example.com` to `.env`. Include the port if it's non-default, and omit any path or trailing slash.

### Upgrade an existing installation

The upgrade path depends on which database you use.

- **SQLite:** Upgrade to `v0.12.0` with the existing volume, then [import with `v0.13.0`](https://github.com/pklink/presswerk/blob/v0.13.0/docs/migrate-to-postgresql.md) before upgrading further.
- **PostgreSQL:** Back up the database and upgrade directly to the target release using the steps above. Keep the same Compose project and database, then verify your orders and settings.

### Build from source

From a full repository checkout, run `docker compose pull db` followed by `docker compose up -d --build --pull never` and open <http://localhost:4000>.

## Development and contributing

With Docker running, run the checks. The integration suite creates isolated databases in a temporary PostgreSQL container:

```sh
mise run check
```

With Docker available, install Playwright's Chromium once after `mise run setup` and run the browser smoke suite:

```sh
mise exec -- npm --prefix frontend exec -- playwright install chromium
mise run browser
```

The suite builds both Docker images and starts a separate Compose project with Caddy on `127.0.0.1:4180` and a temporary PostgreSQL volume. CI runs both checks before publishing the images.

Bug reports and suggestions are welcome. To contribute code, fork the repository, create a branch, run the checks above, and open a pull request with a short description. Please keep the app simple and single-user, and support both UI languages.

Add new database changes as versioned SQL migrations in `src/main/resources/db/migration/postgresql`. Keep applied migrations unchanged so Flyway can validate their checksums.

UI strings live in `frontend/src/messages.properties` and `frontend/src/messages_de.properties`. Add new strings to both bundles.

To prepare a release, run `mise run release -- patch` (or `minor` / `major`) with a clean working tree. The task checks the project, commits and tags the release (e.g. `v0.1.1`), then commits the next development version (`0.1.2-dev`). It does not push; push the commits and tag when ready.

**AI disclosure:** A large part of the code in this project is AI-generated.

## License

Presswerk is licensed under the [MIT License](LICENSE).
