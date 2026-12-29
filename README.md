# Presswerk

**Keep track of your vinyl orders.** Presswerk (German for "pressing plant", pronounced /ˈpʁɛsˌvɛʁk/) is a small, self-hosted app for one person. It requires no login or external services and stores your records in a local SQLite database.

<p>
  <img src="docs/screenshots/order-dashboard.png" alt="Presswerk dashboard with order counts and regular orders and preorders grouped by release month" width="960">
  <br><em>Order counts and the release overview.</em>
</p>

## Features

- Create, edit, and delete vinyl orders with artist, album, shop, order and release dates, price, links, and notes
- Track delivery as ordered, shipped, received, or cancelled. New entries default to regular orders; mark an order as a preorder independently of its status or release date
- See order counts and all open orders (ordered or shipped) with a release date grouped by release month, including past releases
- Search by artist or album, filter by status or order type (all orders, preorders only, or regular orders only), and sort by release date or artist

The UI supports English (default) and German. Change the language and display currency in Settings. Presswerk uses Java 25, Micronaut, GraphQL, SQLite, and Vue. The web UI requires JavaScript. In Docker, Caddy serves the built UI and forwards API requests to Micronaut.

## Screenshots

| Orders on desktop | Orders on mobile |
|:------------------|:-----------------|
| <img src="docs/screenshots/orders.png" alt="Desktop order list with search, status and order type filters, and a Preorder badge beside the status" width="800"> | <img src="docs/screenshots/orders-mobile.png" alt="Mobile order list with stacked filters and Preorder badges on order cards" width="260"> |

## Upgrading from preorders

Back up your SQLite database before upgrading. At startup, Presswerk migrates existing entries to orders, keeps their IDs, and marks them all as preorders. The old `preordered` status becomes `ordered`; shipped, received, and cancelled are unchanged.

Bookmarks under `/preorders` redirect to the corresponding `/orders` page, keeping the order ID and filters. Saved links using `status=preordered` use `status=ordered` instead.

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

Presswerk starts with English and EUR. Changes saved in Settings apply across browsers using the same installation. Changing the currency does not convert stored prices.

## GraphQL clients

Open GraphiQL at <http://127.0.0.1:5173/graphiql> with both local development servers running,
or at <http://localhost:4000/graphiql> with the default Docker Compose configuration.
If you use a different host or port, add `/graphiql` to the address you use for Presswerk.
GraphiQL loads the running schema from the same-origin `/graphql` endpoint for documentation and autocomplete.

Update custom clients to use `order` and `orders` queries, order mutations such as `createOrder`, and the `ORDERED` status. Read or set the boolean `preorder` field for classification.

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

UI strings live in `frontend/src/messages.properties` and `frontend/src/messages_de.properties`. Add new strings to both bundles.

To prepare a release, run `mise run release -- patch` (or `minor` / `major`) with a clean working tree. The task checks the project, commits and tags the release (e.g. `v0.1.1`), then commits the next development version (`0.1.2-dev`). It does not push; push the commits and tag when ready.

**AI disclosure:** A large part of the code in this project is AI-generated.

## License

Presswerk is licensed under the [MIT License](LICENSE).
