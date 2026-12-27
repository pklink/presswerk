package presswerk;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.exceptions.BeanInstantiationException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class PreorderMigrationsTest {
    @TempDir Path temp;

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void upgradesOlderPhoenixSchemasAndPreservesData(int version) throws Exception {
        String url = fixture("phoenix-preorders-v" + version + ".sql");
        List<String> phoenixHistory = values(url, "SELECT version FROM schema_migrations ORDER BY version");
        try (var context = start()) {
            var preorders = context.getBean(Preorders.class);
            var existing = preorders.find(41);
            assertEquals(41, existing.id());
            assertEquals(1, existing.version());
            assertNull(existing.artist());
            assertEquals("Existing album", existing.album());
            assertEquals("Shop", existing.shop());
            assertEquals(Preorder.Status.SHIPPED, existing.status());
            assertEquals("https://example.org/cover.png", existing.coverUrl());
            assertEquals("https://example.org/article", existing.articleUrl());
            assertEquals(version == 1 ? null : "https://example.org/order", existing.orderUrl());
            assertEquals(LocalDate.of(2026, 10, 2), existing.orderedAt());
            assertEquals(LocalDate.of(2026, 11, 12), existing.releaseDate());
            assertEquals(Instant.parse("2026-10-02T13:14:15Z"), existing.insertedAt());
            assertEquals(Instant.parse("2026-10-03T14:15:16Z"), existing.updatedAt());
            assertEquals("First pressing", existing.notes());
            assertNull(existing.price());

            var inserted = preorders.create(Map.of("album", "existing album", "price", "24.99"));
            assertEquals(124, inserted.preorder().id());
            var duplicate = preorders.create(Map.of("album", "Existing album"));
            assertEquals(List.of(new Preorders.FieldError("artist", Preorders.ErrorCode.DUPLICATE)), duplicate.errors());
        }
        try (var context = start()) {
            assertEquals("24.99", context.getBean(Preorders.class).find(124).price().toPlainString());
            var history = values(url, "SELECT version || ':' || type FROM flyway_schema_history ORDER BY installed_rank");
            assertEquals(version + ":BASELINE", history.getFirst());
            assertEquals("6:SQL", history.getLast());
            assertEquals(7 - version, history.size());
            assertEquals(phoenixHistory, values(url, "SELECT version FROM schema_migrations ORDER BY version"));
        }
    }

    @Test
    void preservesTheSequenceWhenAllOldPreordersWereDeleted() throws Exception {
        String url = fixture("phoenix-preorders-v2.sql");
        execute(url, "DELETE FROM preorders");
        try (var context = start()) {
            var preorders = context.getBean(Preorders.class);
            assertEquals(124, preorders.create(Map.of("album", "After the upgrade")).preorder().id());
        }
    }

    @Test
    void initializesAnEmptyPhoenixDatabase() throws Exception {
        String url = url();
        execute(url, "CREATE TABLE schema_migrations (version INTEGER PRIMARY KEY, inserted_at TEXT)");
        try (var context = start()) {
            var preorders = context.getBean(Preorders.class);
            assertEquals(1, preorders.create(Map.of("album", "First preorder")).preorder().id());
            assertEquals(List.of("0", "1", "2", "3", "4", "5", "6"),
                    values(url, "SELECT version FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank"));
        }
    }

    @Test
    void baselinesTheFinalJavaSchemaWithoutAPhoenixLedger() throws Exception {
        String url = fixture("phoenix-preorders.sql");
        execute(url, "DROP TABLE schema_migrations");
        try (var context = start()) {
            assertEquals("12.3", context.getBean(Preorders.class).find(41).price().toPlainString());
            assertEquals(List.of("4:BASELINE", "5:SQL", "6:SQL"),
                    values(url, "SELECT version || ':' || type FROM flyway_schema_history ORDER BY installed_rank"));
        }
    }

    @Test
    void upgradesAnExistingFlywayDatabaseWithoutChangingPrices() throws Exception {
        String url = url();
        Flyway.configure().dataSource(url, null, null).target("5").load().migrate();
        execute(url, """
                INSERT INTO preorders (album, price, inserted_at, updated_at)
                VALUES ('Existing album', 24.99, '2026-10-02T13:14:15', '2026-10-02T13:14:15')
                """);
        try (var context = start()) {
            assertEquals("24.99", context.getBean(Preorders.class).find(1).price().toPlainString());
            assertEquals(List.of("6"), values(url, "SELECT version FROM flyway_schema_history WHERE version = '6'"));
            assertEquals(List.of("currency:EUR:1", "language:en:1"), values(url,
                    "SELECT key || ':' || value || ':' || version FROM client_config ORDER BY key"));
        }
    }

    @Test
    void settingsWithoutAStoredRowUseTheDefaultAndCanBeSaved() throws Exception {
        try (var context = start()) {
            execute(url(), "DELETE FROM client_config WHERE key = 'currency'");
            var repository = context.getBean(PreorderRepository.class);
            assertEquals(new ClientConfig.Setting("EUR", 0), repository.clientConfig().currency());
            assertEquals(new ClientConfig.Setting("USD", 1),
                    repository.saveClientConfig(List.of(new ClientConfig.Change("currency", "USD", 0)))
                            .clientConfig().currency());
            var stale = repository.saveClientConfig(List.of(new ClientConfig.Change("currency", "CAD", 0)));
            assertEquals(Preorders.ErrorCode.STALE_EDIT, stale.errors().getFirst().code());
            assertEquals(new ClientConfig.Setting("USD", 1), repository.clientConfig().currency());
        }
    }

    @Test
    void rejectsPhoenixHistoryThatDisagreesWithThePhysicalSchema() throws Exception {
        String url = fixture("phoenix-preorders-v2.sql");
        execute(url, "DELETE FROM schema_migrations WHERE version = 20261003000000");
        var error = assertThrows(BeanInstantiationException.class, this::start);
        assertTrue(error.getMessage().contains("Incompatible Presswerk schema or migration history"));
        assertEquals(List.of(), values(url, "SELECT name FROM sqlite_schema WHERE name = 'flyway_schema_history'"));
        assertEquals(List.of("https://example.org/article"), values(url, "SELECT article_url FROM preorders"));
    }

    @Test
    void rejectsSchemaDriftAfterFlywayHasTakenOver() throws Exception {
        try (var context = start()) {
            assertNotNull(context.getBean(Preorders.class));
        }
        execute(url(), "DROP INDEX preorders_artist_album_index");
        execute(url(), """
                CREATE UNIQUE INDEX preorders_artist_album_index ON preorders (coalesce(artist, ''), album COLLATE NOCASE)
                """);
        var error = assertThrows(BeanInstantiationException.class, this::start);
        assertTrue(error.getMessage().contains("Incompatible Presswerk schema or migration history"));
    }

    private ApplicationContext start() {
        return ApplicationContext.run(Map.of("presswerk.database-path", temp.resolve("preorders.db").toString()));
    }

    private String fixture(String name) throws Exception {
        String url = url();
        try (var input = Objects.requireNonNull(getClass().getResourceAsStream("/" + name));
             var connection = DriverManager.getConnection(url);
             var sql = connection.createStatement()) {
            for (String ddl : new String(input.readAllBytes(), StandardCharsets.UTF_8).split(";\\s*")) {
                sql.executeUpdate(ddl);
            }
        }
        return url;
    }

    private String url() {
        return "jdbc:sqlite:" + temp.resolve("preorders.db");
    }

    private static void execute(String url, String query) throws SQLException {
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.executeUpdate(query);
        }
    }

    private static List<String> values(String url, String query) throws SQLException {
        var result = new ArrayList<String>();
        try (var connection = DriverManager.getConnection(url);
             var statement = connection.createStatement();
             var rows = statement.executeQuery(query)) {
            while (rows.next()) {
                result.add(rows.getString(1));
            }
        }
        return result;
    }
}
