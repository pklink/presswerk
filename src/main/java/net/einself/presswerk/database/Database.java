package net.einself.presswerk.database;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;
import org.flywaydb.core.api.FlywayException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

@Context
public class Database {
    private final String url;

    Database(@Value("${presswerk.database-path}") String databasePath) throws SQLException {
        Path path = Path.of(databasePath).toAbsolutePath();
        url = "jdbc:sqlite:" + path;
        try {
            DatabaseMigrations.migrate(url);
        } catch (SQLException | FlywayException e) {
            throw new SQLException("Could not initialize Presswerk database " + path + ": " + e.getMessage(), e);
        }
    }

    public Connection connect() throws SQLException {
        return DriverManager.getConnection(url);
    }
}
