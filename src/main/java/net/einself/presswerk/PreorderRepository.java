package net.einself.presswerk;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;
import org.flywaydb.core.api.FlywayException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Context
class PreorderRepository {
    private final String url;

    PreorderRepository(@Value("${presswerk.database-path}") String databasePath) throws SQLException {
        Path path = Path.of(databasePath).toAbsolutePath();
        url = "jdbc:sqlite:" + path;
        try {
            PreorderMigrations.migrate(url);
        } catch (SQLException | FlywayException e) {
            throw new SQLException("Could not initialize Presswerk database " + path + ": " + e.getMessage(), e);
        }
    }

    Preorder find(long id) throws SQLException {
        return fetch("SELECT * FROM preorders WHERE id = ?", id);
    }

    ClientConfig clientConfig() throws SQLException {
        try (Connection connection = DriverManager.getConnection(url)) {
            return readClientConfig(connection);
        }
    }

    ClientConfig.WriteResult saveClientConfig(List<ClientConfig.Change> changes) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url)) {
            connection.setAutoCommit(false);
            for (ClientConfig.Change change : changes) {
                if (!writeSetting(connection, change)) {
                    connection.rollback();
                    Preorders.FieldError error = new Preorders.FieldError(change.key(), Preorders.ErrorCode.STALE_EDIT);
                    return new ClientConfig.WriteResult(null, List.of(error));
                }
            }
            ClientConfig config = readClientConfig(connection);
            connection.commit();
            return new ClientConfig.WriteResult(config, List.of());
        }
    }

    private static ClientConfig readClientConfig(Connection connection) throws SQLException {
        Map<String, ClientConfig.Setting> settings = new HashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT key, value, version FROM client_config")) {
            while (rows.next()) {
                settings.put(rows.getString("key"), new ClientConfig.Setting(rows.getString("value"), rows.getLong("version")));
            }
        }
        return new ClientConfig(settings.getOrDefault("language", ClientConfig.DEFAULT_LANGUAGE),
                settings.getOrDefault("currency", ClientConfig.DEFAULT_CURRENCY));
    }

    private static boolean writeSetting(Connection connection, ClientConfig.Change change) throws SQLException {
        boolean insert = change.expectedVersion() == 0;
        try (PreparedStatement statement = connection.prepareStatement(insert
                ? "INSERT INTO client_config (value, key, version) VALUES (?, ?, 1) ON CONFLICT(key) DO NOTHING"
                : "UPDATE client_config SET value = ?, version = version + 1 WHERE key = ? AND version = ?")) {
            statement.setString(1, change.value());
            statement.setString(2, change.key());
            if (!insert) {
                statement.setLong(3, change.expectedVersion());
            }
            return statement.executeUpdate() == 1;
        }
    }

    List<Preorder> list(String search, Preorder.Status status, Preorders.Sort sort) throws SQLException {
        String pattern = search == null || search.isBlank() ? null
                : "%" + search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String order = sort == Preorders.Sort.ARTIST
                ? "lower(artist), lower(album), id"
                : "release_date IS NULL, release_date, lower(artist), id";
        String stored = status == null ? null : storedStatus(status);
        return query("""
                SELECT * FROM preorders
                WHERE (? IS NULL OR artist LIKE ? ESCAPE '!' OR album LIKE ? ESCAPE '!')
                  AND (? IS NULL OR status = ?)
                ORDER BY
                """ + order, pattern, pattern, pattern, stored, stored);
    }

    Preorder insert(Map<Preorder.Field, Object> values) throws SQLException {
        String columns = values.keySet().stream().map(Preorder.Field::column).collect(Collectors.joining(", "));
        String placeholders = String.join(", ", Collections.nCopies(values.size(), "?"));
        List<Object> parameters = new ArrayList<>(values.values());
        String now = now();
        parameters.add(now);
        parameters.add(now);
        return fetch("INSERT INTO preorders (" + columns + ", inserted_at, updated_at) VALUES ("
                + placeholders + ", ?, ?) RETURNING *", parameters.toArray());
    }

    Preorder update(long id, long expectedVersion, Map<Preorder.Field, Object> values) throws SQLException {
        if (values.isEmpty()) {
            return fetch("SELECT * FROM preorders WHERE id = ? AND version = ?", id, expectedVersion);
        }
        String assignments = values.keySet().stream().map(field -> field.column() + " = ?")
                .collect(Collectors.joining(", "));
        List<Object> parameters = new ArrayList<>(values.values());
        parameters.add(now());
        parameters.add(id);
        parameters.add(expectedVersion);
        return fetch("UPDATE preorders SET " + assignments
                        + ", updated_at = ?, version = version + 1 WHERE id = ? AND version = ? RETURNING *",
                parameters.toArray());
    }

    Preorder delete(long id) throws SQLException {
        return fetch("DELETE FROM preorders WHERE id = ? RETURNING *", id);
    }

    Preorder quickUpdateStatus(long id, Preorder.Status expected, Preorder.Status target) throws SQLException {
        return fetch("""
                UPDATE preorders SET status = ?, updated_at = ?, version = version + 1
                WHERE id = ? AND status = ? RETURNING *
                """, target, now(), id, expected);
    }

    boolean duplicate(Long id, String artist, String album) throws SQLException {
        return fetch("""
                SELECT * FROM preorders
                WHERE coalesce(artist, '') = coalesce(?, '') AND album = ? AND id IS NOT ?
                LIMIT 1
                """, artist, album, id) != null;
    }

    private Preorder fetch(String sql, Object... parameters) throws SQLException {
        List<Preorder> rows = query(sql, parameters);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private List<Preorder> query(String sql, Object... parameters) throws SQLException {
        List<Preorder> results = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                Object value = parameters[i];
                if (value instanceof Long id) {
                    statement.setLong(i + 1, id);
                } else if (value instanceof Preorder.Status status) {
                    statement.setString(i + 1, storedStatus(status));
                } else {
                    statement.setString(i + 1, Objects.toString(value, null));
                }
            }
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    results.add(read(row));
                }
            }
        }
        return results;
    }

    private static Preorder read(ResultSet row) throws SQLException {
        return new Preorder(row.getLong("id"), row.getString("artist"), row.getString("album"),
                row.getString("shop"), date(row.getString("ordered_at")),
                date(row.getString("release_date")),
                Preorder.Status.valueOf(row.getString("status").toUpperCase(Locale.ROOT)),
                row.getString("cover_url"), row.getString("article_url"), row.getString("order_url"),
                row.getString("notes"), timestamp(row.getString("inserted_at")),
                timestamp(row.getString("updated_at")), row.getBigDecimal("price"), row.getLong("version"));
    }

    private static String storedStatus(Preorder.Status status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    private static LocalDate date(String value) {
        return value == null ? null : LocalDate.parse(value);
    }

    private static Instant timestamp(String value) {
        String iso = value.replace(' ', 'T');
        return Instant.parse(iso.endsWith("Z") ? iso : iso + "Z");
    }

    private static String now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
    }
}
