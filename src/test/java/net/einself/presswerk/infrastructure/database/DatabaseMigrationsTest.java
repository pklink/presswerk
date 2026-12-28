package net.einself.presswerk.infrastructure.database;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.exceptions.BeanInstantiationException;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.CreatePreorder;
import net.einself.presswerk.preorder.application.port.in.PreorderQueries;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.in.GetClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class DatabaseMigrationsTest {
    @TempDir Path temp;

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void upgradesOlderPhoenixSchemasAndPreservesData(int version) throws Exception {
        // Arrange
        String url = fixture("phoenix-preorders-v" + version + ".sql");
        List<String> phoenixHistory = values(url, "SELECT version FROM schema_migrations ORDER BY version");

        // Act
        try (ApplicationContext context = start()) {
            Preorder existing = context.getBean(PreorderQueries.class).get(41);
            List<String> history = values(url, "SELECT version || ':' || type FROM flyway_schema_history ORDER BY installed_rank");
            List<String> retainedPhoenixHistory = values(url, "SELECT version FROM schema_migrations ORDER BY version");

            // Assert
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
            assertEquals(version + ":BASELINE", history.getFirst());
            assertEquals("6:SQL", history.getLast());
            assertEquals(7 - version, history.size());
            assertEquals(phoenixHistory, retainedPhoenixHistory);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void acceptsWritesAfterUpgradingOlderPhoenixSchemas(int version) throws Exception {
        // Arrange
        fixture("phoenix-preorders-v" + version + ".sql");

        // Act
        try (ApplicationContext context = start()) {
            CreatePreorder createPreorder = context.getBean(CreatePreorder.class);
            PreorderWriteResult inserted = createPreorder.execute(Map.of("album", "existing album", "price", "24.99"));
            PreorderWriteResult duplicate = createPreorder.execute(Map.of("album", "Existing album"));

            // Assert
            assertEquals(124, inserted.preorder().id());
            assertEquals(List.of(new FieldError("artist", ErrorCode.DUPLICATE)), duplicate.errors());
        }
        // Act
        try (ApplicationContext context = start()) {
            Preorder persisted = context.getBean(PreorderQueries.class).get(124);

            // Assert
            assertEquals("24.99", persisted.price().toPlainString());
        }
    }

    @Test
    void preservesTheSequenceWhenAllOldPreordersWereDeleted() throws Exception {
        // Arrange
        String url = fixture("phoenix-preorders-v2.sql");
        execute(url, "DELETE FROM preorders");

        // Act
        try (ApplicationContext context = start()) {
            CreatePreorder createPreorder = context.getBean(CreatePreorder.class);
            PreorderWriteResult inserted = createPreorder.execute(Map.of("album", "After the upgrade"));

            // Assert
            assertEquals(124, inserted.preorder().id());
        }
    }

    @Test
    void initializesAnEmptyPhoenixDatabase() throws Exception {
        // Arrange
        String url = url();
        execute(url, "CREATE TABLE schema_migrations (version INTEGER PRIMARY KEY, inserted_at TEXT)");

        // Act
        try (ApplicationContext context = start()) {
            CreatePreorder createPreorder = context.getBean(CreatePreorder.class);
            PreorderWriteResult inserted = createPreorder.execute(Map.of("album", "First preorder"));
            List<String> history = values(url, "SELECT version FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank");

            // Assert
            assertEquals(1, inserted.preorder().id());
            assertEquals(List.of("0", "1", "2", "3", "4", "5", "6"), history);
        }
    }

    @Test
    void baselinesTheFinalJavaSchemaWithoutAPhoenixLedger() throws Exception {
        // Arrange
        String url = fixture("phoenix-preorders.sql");
        execute(url, "DROP TABLE schema_migrations");

        // Act
        try (ApplicationContext context = start()) {
            Preorder existing = context.getBean(PreorderQueries.class).get(41);
            List<String> history = values(url, "SELECT version || ':' || type FROM flyway_schema_history ORDER BY installed_rank");

            // Assert
            assertEquals("12.3", existing.price().toPlainString());
            assertEquals(List.of("4:BASELINE", "5:SQL", "6:SQL"), history);
        }
    }

    @Test
    void upgradesAnExistingFlywayDatabaseWithoutChangingPrices() throws Exception {
        // Arrange
        String url = url();
        Flyway.configure().dataSource(url, null, null).target("5").load().migrate();
        execute(url, """
                INSERT INTO preorders (album, price, inserted_at, updated_at)
                VALUES ('Existing album', 24.99, '2026-10-02T13:14:15', '2026-10-02T13:14:15')
                """);

        // Act
        try (ApplicationContext context = start()) {
            Preorder existing = context.getBean(PreorderQueries.class).get(1);
            List<String> history = values(url, "SELECT version FROM flyway_schema_history WHERE version = '6'");
            List<String> settings = values(url, "SELECT key || ':' || value || ':' || version FROM client_config ORDER BY key");

            // Assert
            assertEquals("24.99", existing.price().toPlainString());
            assertEquals(List.of("6"), history);
            assertEquals(List.of("currency:EUR:1", "language:en:1"), settings);
        }
    }

    @Test
    void settingsWithoutAStoredRowUseTheDefaultAndCanBeSaved() throws Exception {
        // Arrange
        try (ApplicationContext context = start()) {
            execute(url(), "DELETE FROM client_config WHERE key = 'currency'");
            GetClientConfig getClientConfig = context.getBean(GetClientConfig.class);
            SaveClientConfig saveClientConfig = context.getBean(SaveClientConfig.class);

            // Act
            ClientConfig.Setting defaultCurrency = getClientConfig.execute().currency();
            ClientConfig.WriteResult saved = saveClientConfig.execute(null, new SaveClientConfig.Edit("USD", "0"));
            ClientConfig.WriteResult stale = saveClientConfig.execute(null, new SaveClientConfig.Edit("CAD", "0"));
            ClientConfig.Setting persisted = getClientConfig.execute().currency();

            // Assert
            assertEquals(new ClientConfig.Setting("EUR", 0), defaultCurrency);
            assertEquals(new ClientConfig.Setting("USD", 1), saved.clientConfig().currency());
            assertEquals(ErrorCode.STALE_EDIT, stale.errors().getFirst().code());
            assertEquals(new ClientConfig.Setting("USD", 1), persisted);
        }
    }

    @Test
    void rejectsPhoenixHistoryThatDisagreesWithThePhysicalSchema() throws Exception {
        // Arrange
        String url = fixture("phoenix-preorders-v2.sql");
        execute(url, "DELETE FROM schema_migrations WHERE version = 20261003000000");

        // Act
        BeanInstantiationException error = assertThrows(BeanInstantiationException.class, this::start);
        List<String> flywayHistory = values(url, "SELECT name FROM sqlite_schema WHERE name = 'flyway_schema_history'");
        List<String> articleUrls = values(url, "SELECT article_url FROM preorders");

        // Assert
        assertTrue(error.getMessage().contains("Incompatible Presswerk schema or migration history"));
        assertEquals(List.of(), flywayHistory);
        assertEquals(List.of("https://example.org/article"), articleUrls);
    }

    @Test
    void rejectsSchemaDriftAfterFlywayHasTakenOver() throws Exception {
        // Arrange
        try (ApplicationContext context = start()) {
            assertNotNull(context.getBean(PreorderQueries.class));
        }
        execute(url(), "DROP INDEX preorders_artist_album_index");
        execute(url(), """
                CREATE UNIQUE INDEX preorders_artist_album_index ON preorders (coalesce(artist, ''), album COLLATE NOCASE)
                """);

        // Act
        BeanInstantiationException error = assertThrows(BeanInstantiationException.class, this::start);

        // Assert
        assertTrue(error.getMessage().contains("Incompatible Presswerk schema or migration history"));
    }

    private ApplicationContext start() {
        return ApplicationContext.run(Map.of("presswerk.database-path", temp.resolve("preorders.db").toString()));
    }

    private String fixture(String name) throws Exception {
        String url = url();
        try (InputStream input = Objects.requireNonNull(getClass().getResourceAsStream("/" + name));
             Connection connection = DriverManager.getConnection(url);
             Statement sql = connection.createStatement()) {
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
        try (Connection connection = DriverManager.getConnection(url); Statement statement = connection.createStatement()) {
            statement.executeUpdate(query);
        }
    }

    private static List<String> values(String url, String query) throws SQLException {
        List<String> result = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(query)) {
            while (rows.next()) {
                result.add(rows.getString(1));
            }
        }
        return result;
    }
}
