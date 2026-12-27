package net.einself.presswerk.settings;

import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import net.einself.presswerk.database.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Singleton
public class ClientConfigRepository {
    private final Database database;

    ClientConfigRepository(Database database) {
        this.database = database;
    }

    public ClientConfig clientConfig() throws SQLException {
        try (Connection connection = database.connect()) {
            return readClientConfig(connection);
        }
    }

    public ClientConfig.WriteResult saveClientConfig(List<ClientConfig.Change> changes) throws SQLException {
        try (Connection connection = database.connect()) {
            connection.setAutoCommit(false);
            for (ClientConfig.Change change : changes) {
                if (!writeSetting(connection, change)) {
                    connection.rollback();
                    FieldError error = new FieldError(change.key(), ErrorCode.STALE_EDIT);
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
}
