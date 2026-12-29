# Migrate from SQLite to PostgreSQL

The import requires **Presswerk v0.12.0 (SQLite Flyway V7)** and an **unused PostgreSQL 19 target initialized by Presswerk in the `public` schema**. Upgrade older SQLite installations to `v0.12.0` first. The import leaves SQLite untouched and assigns new UUIDv7 order IDs.

## 1. Back up SQLite

In the old Compose directory, keep the Compose file, `.env` with the pinned SQLite release, and volume for rollback:

```sh
docker compose stop
mkdir -m 700 ../presswerk-sqlite-backup
docker compose cp backend:/data/. ../presswerk-sqlite-backup/
```

Keep any copied `-wal` and `-shm` files with the database. Leave the old app stopped.

## 2. Import

In a sibling directory, check out the new release. Install [mise](https://mise.jdx.dev) and set these values in the new `.env`:

- `PRESSWERK_VERSION` to the new release tag
- `PRESSWERK_DB_PASSWORD` to your chosen PostgreSQL password
- `PRESSWERK_BIND` to `127.0.0.1:4181` for verification; leave `PRESSWERK_PUBLIC_ORIGIN` unset

```sh
mise install node
docker compose -p presswerk-pg pull
docker compose -p presswerk-pg -f docker-compose.yml -f docker-compose.dev.yml up -d --no-build backend
```

Once the backend has started and initialized PostgreSQL, run:

```sh
mise run db:import -- "../presswerk-sqlite-backup/presswerk.db" "postgresql://127.0.0.1:5432/presswerk" presswerk
```

Enter the database password when prompted, or set `DATABASE_PASSWORD` for a non-interactive run. For an existing PostgreSQL server, skip the Compose startup, initialize the unused database with Presswerk and pass its URL and username to the task.

If the import reports `U+0000` (a null character), correct the named field in a copy of the SQLite backup and retry.
Creation and update timestamps are rounded to PostgreSQL's microsecond precision.

## 3. Verify and switch over

```sh
verify='SELECT count(*) FROM orders; SELECT key, value, version FROM client_config ORDER BY key;'
sqlite3 -readonly ../presswerk-sqlite-backup/presswerk.db "$verify"
docker compose -p presswerk-pg exec -T db psql -XAt -U presswerk -d presswerk -c "$verify"
docker compose -p presswerk-pg up -d --no-build
```

- Compare the counts and settings. At <http://127.0.0.1:4181>, check imported order details and create a test order. Both should display UUIDv7 IDs. Delete the test order after checking. Old numeric order URLs return HTTP 404.
- Restore your usual `PRESSWERK_BIND` and, if used, `PRESSWERK_PUBLIC_ORIGIN`. Run `docker compose -p presswerk-pg up -d --no-build` again and switch your reverse proxy if needed.

## Roll back

Before accepting real writes, run `docker compose -p presswerk-pg stop` in the new directory and `docker compose up -d --no-build` in the old one. Restore the old reverse proxy target if needed. After accepting real writes, back up PostgreSQL before rolling back: those changes are absent from SQLite and there is no reverse importer.
