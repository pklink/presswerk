# Presswerk

**Keep track of your vinyl preorders.** Presswerk (German for "pressing plant", pronounced /ˈpʁɛsˌvɛʁk/) is a small, self-hosted app for one person. No login, no external services - just your records in a local SQLite database.

<p>
  <img src="docs/screenshots/dashboard.png" alt="Presswerk dashboard with preorder counts and open preorders grouped by release month" width="960">
</p>

## Features

- Create, edit, and delete preorders with artist, album, shop, order and release dates, links, and notes
- Track statuses: preordered, shipped, received, or cancelled
- View status counts and open preorders grouped by release month on the dashboard
- Search by artist or album, filter by status, and sort by release date or artist

The UI supports English (default) and German. Switch languages in the footer; your choice is stored in your browser session. Built with Java 25, Micronaut, Thymeleaf, GraphQL, and SQLite. The main workflows also work with JavaScript disabled.

## Screenshots

| Preorders on desktop                                                                                                                    | Preorders on mobile                                                                                                                    |
|:----------------------------------------------------------------------------------------------------------------------------------------|:---------------------------------------------------------------------------------------------------------------------------------------|
| <img src="docs/screenshots/preorders.png" alt="Desktop preorder list with search, status filter, and release-date sorting" width="800"> | <img src="docs/screenshots/preorders-mobile.png" alt="Mobile preorder list with stacked filters and compact record cards" width="260"> |

## Quick start

Install [mise](https://mise.jdx.dev) and Git, then run from the project directory:

```sh
mise install
mise run setup
mise run dev
```

Open <http://127.0.0.1:4000>. `mise run setup` installs dependencies and builds assets. The app creates `presswerk-java.db` at first startup. Set `DATABASE_PATH` to use another file, or `PORT` to use another port.

## Configuration

Presswerk reads an optional JSON config file at startup. Copy the example and adjust it:

```sh
cp config/presswerk.example.json config/presswerk.json
```

```json
{
  "default_locale": "en",
  "currency": "EUR"
}
```

| Key | Values | Description |
|:----|:-------|:------------|
| `default_locale` | `"en"`, `"de"` | Default UI language for new visitors. Users can still switch languages in the footer; their choice is stored in the browser session. |
| `currency` | Currency code, e.g. `"USD"` | Label shown with prices and in the form. Defaults to `"EUR"`; prices are not converted. |

The file path defaults to `config/presswerk.json` locally and `/config/presswerk.json` in Docker. It can be changed with the `PRESSWERK_CONFIG` environment variable. A missing file logs a warning; defaults are used.

## Run with Docker

### Docker Compose

Start the app with `docker compose up -d --build` and open <http://localhost:4000>. The SQLite database stays at `/data/presswerk.db` in the `presswerk-data` Docker volume. Flyway initializes empty volumes and applies pending migrations at startup. Run only one instance against the volume during an upgrade.

To use your JSON configuration, add a config directory mount to `docker-compose.yml`:

```yaml
services:
  presswerk:
    volumes:
      - presswerk-data:/data
      - ./config:/config:ro
```

**Note:** Presswerk has no login. The default Docker configuration publishes port 4000, so do not expose an instance with personal data to the internet without access protection.

### Published image

The image is built on every push to `main` (`dev`) and on version tags (`latest` and `vX.Y.Z`) and published to GitHub Container Registry (GHCR) as `ghcr.io/pklink/presswerk`. Multi-arch images are available for `linux/amd64` and `linux/arm64`.

```sh
docker run -d --name presswerk \
  -p 4000:4000 \
  -v presswerk-data:/data \
  ghcr.io/pklink/presswerk:latest
```

To use your JSON configuration, mount the config directory:

```sh
docker run -d --name presswerk \
  -p 4000:4000 \
  -v presswerk-data:/data \
  -v ./config:/config:ro \
  ghcr.io/pklink/presswerk:latest
```

Use a pinned `vX.Y.Z` tag to stay on a specific release.

### Upgrade from Phoenix

Java can upgrade any of the four Phoenix schema versions directly, as well as databases initialized by Java before Flyway. It checks the existing schema and, where present, its Phoenix migration history before adopting it. A mismatch stops startup without upgrading the database.

1. Stop the Phoenix container and back up the entire volume, including any SQLite companion files. For an existing Compose installation, run the following from the same Compose project:

   ```sh
   container=$(docker compose ps --all --quiet presswerk)
   volume=$(docker inspect --format '{{range .Mounts}}{{if eq .Destination "/data"}}{{.Name}}{{end}}{{end}}' "$container")
   backup="$PWD/presswerk-before-java-$(date -u +%Y%m%dT%H%M%SZ).tar.gz"
   test -n "$volume" && docker compose stop presswerk &&
     (set -C; docker run --rm --mount "type=volume,src=$volume,dst=/data,readonly" \
       alpine tar -C /data -czf - . > "$backup") &&
     tar -tzf "$backup"
   ```

2. Use the same Compose project and volume with the Java checkout, then run `docker compose up -d --build`. If you deploy a published image instead, recreate the stopped container with a Java image tag, the same `/data` volume, and the same port mapping. Java does not need `SECRET_KEY_BASE` or `PHX_HOST`; keep the old settings available for rollback.
3. Open an existing preorder, save a change, and restart the Java container to check that the change persists.

If you need to roll back, stop Java, restore the backup into a **new** volume, and start the pinned Phoenix image against that volume. Keep the Java volume if you need to recover changes made after the backup.

## Development and contributing

To run tests and checks:

```sh
mise run check
```

Bug reports and suggestions are welcome. To contribute code, fork the repository, create a branch, run the checks above, and open a pull request with a short description. Please keep the app simple and single-user, and support both UI languages.

For a compatibility check on an existing Phoenix database, run `mise exec -- ./gradlew check -PphoenixDb=/path/to/presswerk.db`. The test snapshots the source database read-only and writes only to the copy.

Add new database changes as versioned SQL migrations in `src/main/resources/db/migration`. Keep applied migrations unchanged so Flyway can validate their checksums.

UI strings live in `src/main/resources/messages.properties` and `messages_de.properties`. Add new strings to both bundles.

To prepare a release, run `mise run release -- patch` (or `minor` / `major`) with a clean working tree. The task checks the project, commits and tags the release (e.g. `v0.1.1`), then commits the next development version (`0.1.2-dev`). It does not push; push the commits and tag when ready.

**AI disclosure:** A large part of the code in this project is AI-generated.

## License

Presswerk is licensed under the [MIT License](LICENSE).
