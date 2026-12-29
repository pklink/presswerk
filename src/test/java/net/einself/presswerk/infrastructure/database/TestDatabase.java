package net.einself.presswerk.infrastructure.database;

import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;

public final class TestDatabase implements AutoCloseable {
    private static class Server {
        private static final PostgreSQLContainer INSTANCE = new PostgreSQLContainer("postgres:17-bookworm")
                .withDatabaseName("postgres");

        static {
            INSTANCE.start();
        }
    }

    private final String name = "test_" + UUID.randomUUID().toString().replace("-", "");

    public TestDatabase() throws SQLException {
        admin("CREATE DATABASE " + name);
    }

    public Map<String, Object> properties() {
        return Map.of("presswerk.database-url", url(), "presswerk.database-user", Server.INSTANCE.getUsername(),
                "presswerk.database-password", Server.INSTANCE.getPassword());
    }

    String url() {
        return Server.INSTANCE.getJdbcUrl().replace("/postgres", "/" + name);
    }

    Connection connect() throws SQLException {
        return DriverManager.getConnection(url(), Server.INSTANCE.getUsername(), Server.INSTANCE.getPassword());
    }

    @Override
    public void close() throws SQLException {
        admin("DROP DATABASE " + name);
    }

    private static void admin(String query) throws SQLException {
        try (Connection connection = Server.INSTANCE.createConnection("");
             Statement sql = connection.createStatement()) {
            sql.execute(query);
        }
    }
}
