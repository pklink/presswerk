package net.einself.presswerk.infrastructure.database;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.flywaydb.core.api.output.MigrateResult;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class DatabaseMigrations {
    private static final List<Long> ECTO_VERSIONS = List.of(
            20261002151956L, 20261003000000L, 20261003160000L, 20261010104721L);
    private static final int PHOENIX_FINAL_VERSION = ECTO_VERSIONS.size();
    private static final int LATEST_SCHEMA_VERSION = 7;
    private static final String ECTO_HISTORY = "schema_migrations";
    private static final String FLYWAY_HISTORY = "flyway_schema_history";

    private DatabaseMigrations() {}

    static void migrate(String url) throws SQLException {
        Map<String, String> schema = readSchema(url, "");
        boolean managed = schema.containsKey(FLYWAY_HISTORY);
        Integer baseline = managed || schema.isEmpty() ? null : legacyVersion(url, schema);
        FluentConfiguration config = Flyway.configure().dataSource(url, null, null).table(FLYWAY_HISTORY)
                .group(true).ignoreMigrationPatterns(new String[0]);
        if (baseline != null) {
            config.baselineVersion(Integer.toString(baseline))
                    .baselineDescription("Existing Presswerk schema");
        }

        Flyway flyway = config.load();
        if (managed) {
            verifyManagedSchema(url, flyway);
        } else if (baseline != null) {
            flyway.baseline();
        }
        MigrateResult result = flyway.migrate();
        if (!managed || result.migrationsExecuted > 0) {
            verifyManagedSchema(url, flyway);
        }
    }

    private static int legacyVersion(String url, Map<String, String> schema) throws SQLException {
        String history = schema.remove(ECTO_HISTORY);
        // The Java release before Flyway created only the final preorder schema, with no ledger.
        int version = PHOENIX_FINAL_VERSION;
        if (history != null) {
            if (!history.equals(normalizeDdl("CREATE TABLE schema_migrations (version INTEGER PRIMARY KEY, inserted_at TEXT)"))) {
                throw incompatible();
            }
            List<Long> applied = new ArrayList<>();
            try (Connection connection = DriverManager.getConnection(url);
                 Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery("SELECT version FROM schema_migrations ORDER BY version")) {
                while (rows.next()) {
                    applied.add(rows.getLong(1));
                }
            }
            version = applied.size();
            if (version > PHOENIX_FINAL_VERSION || !applied.equals(ECTO_VERSIONS.subList(0, version))) {
                throw incompatible();
            }
        }
        if (!new HashSet<>(schema.values()).equals(expectedSchema(version))) {
            throw incompatible();
        }
        return version;
    }

    private static void verifyManagedSchema(String url, Flyway flyway) throws SQLException {
        MigrationInfo current = flyway.info().current();
        if (current == null || current.getVersion() == null) {
            return;
        }
        MigrationVersion actual = current.getVersion();
        for (int version = 0; version <= LATEST_SCHEMA_VERSION; version++) {
            if (actual.equals(MigrationVersion.fromVersion(Integer.toString(version)))) {
                Map<String, String> schema = readSchema(url, " AND lower(tbl_name) IN ('preorders', 'orders', 'client_config')");
                if (!new HashSet<>(schema.values()).equals(expectedSchema(version))) {
                    throw incompatible();
                }
                return;
            }
        }
    }

    private static Map<String, String> readSchema(String url, String filter) throws SQLException {
        Map<String, String> schema = new HashMap<>();
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT name, sql FROM sqlite_schema WHERE name NOT GLOB 'sqlite_*'" + filter)) {
            while (rows.next()) {
                schema.put(rows.getString("name").toLowerCase(Locale.ROOT), normalizeDdl(rows.getString("sql")));
            }
        }
        return schema;
    }

    // The Phoenix schema snapshots include column order, type, defaults and both index definitions.
    private static Set<String> expectedSchema(int version) {
        if (version == 0) {
            return Set.of();
        }
        String artist = version < 3 ? "NOT NULL" : "NULL";
        String table = version < 7 ? "preorders" : "orders";
        String defaultStatus = version < 7 ? "preordered" : "ordered";
        String articleUrl = version == 1 ? "external_url" : "article_url";
        String orderUrl = version < 3 ? "" : "order_url TEXT,";
        String lastColumn = switch (version) {
            case 2 -> ", order_url TEXT";
            case 4 -> ", price DECIMAL(10,2)";
            case 5, 6 -> ", price DECIMAL(10,2), version INTEGER NOT NULL DEFAULT 1";
            case 7 -> ", price DECIMAL(10,2), version INTEGER NOT NULL DEFAULT 1,"
                    + " preorder INTEGER NOT NULL DEFAULT 0 CHECK (preorder IN (0, 1))";
            default -> "";
        };
        String artistKey = version < 3 ? "artist" : "(coalesce(artist, ''))";
        Set<String> schema = new HashSet<>(Set.of(normalizeDdl("""
                CREATE TABLE %s (
                  id INTEGER PRIMARY KEY AUTOINCREMENT, artist TEXT %s, album TEXT NOT NULL,
                  shop TEXT, ordered_at TEXT, release_date TEXT, status TEXT DEFAULT '%s' NOT NULL,
                  cover_url TEXT, %s TEXT, %s notes TEXT, inserted_at TEXT NOT NULL, updated_at TEXT NOT NULL%s
                )
                """.formatted(table, artist, defaultStatus, articleUrl, orderUrl, lastColumn)),
                normalizeDdl("CREATE UNIQUE INDEX %s_artist_album_index ON %s (%s, album)".formatted(table, table, artistKey)),
                normalizeDdl("CREATE INDEX %s_status_index ON %s (status)".formatted(table, table))));
        if (version >= 6) {
            schema.add(normalizeDdl("""
                    CREATE TABLE client_config (
                        key TEXT PRIMARY KEY NOT NULL,
                        value TEXT NOT NULL,
                        version INTEGER NOT NULL CHECK (version > 0)
                    )
                    """));
        }
        return schema;
    }

    private static String normalizeDdl(String ddl) {
        if (ddl == null) {
            return "";
        }
        // Ignore formatting and identifier quotes, but keep SQL string literals exact.
        String[] parts = ddl.split("'", -1);
        for (int i = 0; i < parts.length; i += 2) {
            parts[i] = parts[i].replaceAll("\"(\\w+)\"", "$1")
                    .replaceAll("\\s*([(),])\\s*", "$1")
                    .replaceAll("\\s+", " ").strip().toLowerCase(Locale.ROOT);
        }
        return String.join("'", parts);
    }

    private static SQLException incompatible() {
        return new SQLException("Incompatible Presswerk schema or migration history.");
    }
}
