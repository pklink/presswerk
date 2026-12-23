package presswerk;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Context
class PreorderRepository {
    private final String url;

    PreorderRepository(@Value("${presswerk.database-path}") String databasePath)
            throws IOException, SQLException {
        Path path = Path.of(databasePath).toAbsolutePath();
        url = "jdbc:sqlite:" + path;
        try {
            initialize();
        } catch (SQLException e) {
            throw new SQLException("Could not initialize Presswerk database " + path + ": " + e.getMessage(), e);
        }
    }

    private void initialize() throws IOException, SQLException {
        String[] schema;
        try (var input = PreorderRepository.class.getResourceAsStream("/preorders.sql")) {
            schema = new String(Objects.requireNonNull(input).readAllBytes(), StandardCharsets.UTF_8)
                    .strip().split(";");
        }
        var expected = new HashSet<String>();
        for (String ddl : schema) {
            expected.add(normalizeDdl(ddl));
        }

        try (var connection = DriverManager.getConnection(url);
             var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            boolean empty = true;
            var actual = new HashSet<String>();
            try (var rows = statement.executeQuery("""
                    SELECT tbl_name, sql FROM sqlite_schema WHERE name NOT GLOB 'sqlite_*'
                    """)) {
                while (rows.next()) {
                    empty = false;
                    if ("preorders".equalsIgnoreCase(rows.getString("tbl_name"))) {
                        actual.add(normalizeDdl(rows.getString("sql")));
                    }
                }
            }
            if (empty) {
                for (String ddl : schema) {
                    statement.executeUpdate(ddl);
                }
            } else if (!actual.equals(expected)) {
                throw new SQLException("Incompatible preorder schema. Upgrade older databases with the Phoenix release before switching.");
            }
            connection.commit();
        }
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

    Preorder find(long id) throws SQLException {
        return fetch("SELECT * FROM preorders WHERE id = ?", id);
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
        var columns = values.keySet().stream().map(Preorder.Field::column).collect(Collectors.joining(", "));
        var placeholders = String.join(", ", Collections.nCopies(values.size(), "?"));
        var parameters = new ArrayList<>(values.values());
        String now = now();
        parameters.add(now);
        parameters.add(now);
        return fetch("INSERT INTO preorders (" + columns + ", inserted_at, updated_at) VALUES ("
                + placeholders + ", ?, ?) RETURNING *", parameters.toArray());
    }

    Preorder update(long id, Map<Preorder.Field, Object> values) throws SQLException {
        if (values.isEmpty()) {
            return find(id);
        }
        var assignments = values.keySet().stream().map(field -> field.column() + " = ?")
                .collect(Collectors.joining(", "));
        var parameters = new ArrayList<>(values.values());
        parameters.add(now());
        parameters.add(id);
        return fetch("UPDATE preorders SET " + assignments + ", updated_at = ? WHERE id = ? RETURNING *",
                parameters.toArray());
    }

    Preorder delete(long id) throws SQLException {
        return fetch("DELETE FROM preorders WHERE id = ? RETURNING *", id);
    }

    Preorder quickUpdateStatus(long id, Preorder.Status expected, Preorder.Status target) throws SQLException {
        return fetch("""
                UPDATE preorders SET status = ?, updated_at = ?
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
        var rows = query(sql, parameters);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private List<Preorder> query(String sql, Object... parameters) throws SQLException {
        var results = new ArrayList<Preorder>();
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
                timestamp(row.getString("updated_at")), row.getBigDecimal("price"));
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
