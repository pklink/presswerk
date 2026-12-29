package net.einself.presswerk.infrastructure.database;

import io.micronaut.context.ApplicationContext;
import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.CreateOrder;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.in.GetClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
class PostgresDatabaseTest {
    @Test
    void initializesFreshDatabase() throws Exception {
        // Arrange
        try (TestDatabase database = new TestDatabase();
             ApplicationContext context = ApplicationContext.run(database.properties())) {
            // Act
            OrderWriteResult first = context.getBean(CreateOrder.class).execute(Map.of("album", "First order"));

            // Assert
            assertEquals(7, first.order().id().version());
        }
    }

    @Test
    void replacesExistingOrderIdsWithoutChangingOtherFields() throws Exception {
        // Arrange
        try (TestDatabase database = new TestDatabase()) {
            Map<String, Object> properties = database.properties();
            Flyway.configure().dataSource(database.url(), (String) properties.get("presswerk.database-user"),
                            (String) properties.get("presswerk.database-password"))
                    .locations("classpath:db/migration/postgresql").target("2").load().migrate();
            try (Connection connection = database.connect(); Statement sql = connection.createStatement()) {
                sql.executeUpdate("""
                        INSERT INTO orders (id, artist, album, shop, ordered_at, release_date, status, cover_url,
                                            article_url, order_url, notes, inserted_at, updated_at, price, version, preorder)
                        VALUES (42, 'Artist', 'Album', 'Shop', '2026-10-02', '2026-10-30', 'shipped',
                                'https://example.com/cover', 'https://example.com/article', 'https://example.com/order',
                                'First pressing', '2026-10-02T13:14:15.123456Z', '2026-10-03T14:15:16.012345Z', 24.99, 7, true),
                               (43, NULL, 'Album', NULL, NULL, NULL, 'ordered', NULL, NULL, NULL, 'Second pressing',
                                '2026-10-02T13:14:15Z', '2026-10-02T13:14:15Z', NULL, 1, false)
                        """);
                String originalFields = orderFields(sql);

                // Act
                try (ApplicationContext context = ApplicationContext.run(properties)) {
                    // Assert
                    assertEquals(originalFields, orderFields(sql));
                    try (ResultSet ids = sql.executeQuery("""
                            SELECT count(DISTINCT id) FROM orders WHERE uuid_extract_version(id) = 7
                            """)) {
                        ids.next();
                        assertEquals(2, ids.getInt(1));
                    }
                }
            }
        }
    }

    private static String orderFields(Statement sql) throws SQLException {
        try (ResultSet rows = sql.executeQuery("SELECT jsonb_agg(to_jsonb(o) - 'id' ORDER BY notes) FROM orders o")) {
            rows.next();
            return rows.getString(1);
        }
    }

    @Test
    void settingsWithoutAStoredRowUseTheDefaultAndCanBeSaved() throws Exception {
        // Arrange
        try (TestDatabase database = new TestDatabase();
             ApplicationContext context = ApplicationContext.run(database.properties())) {
            try (Connection connection = database.connect();
                 Statement sql = connection.createStatement()) {
                sql.executeUpdate("DELETE FROM client_config WHERE key = 'currency'");
            }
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
}
