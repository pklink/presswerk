package net.einself.presswerk.database;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Value;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import org.flywaydb.core.api.FlywayException;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

@Context
@Factory
public class Database {
    private final SQLiteDataSource dataSource;

    Database(@Value("${presswerk.database-path}") String databasePath) throws SQLException {
        Path path = Path.of(databasePath).toAbsolutePath();
        String url = "jdbc:sqlite:" + path;
        SQLiteConfig config = new SQLiteConfig();
        // Micronaut marks read connections as read-only after opening them.
        config.setExplicitReadOnly(true);
        dataSource = new SQLiteDataSource(config);
        dataSource.setUrl(url);
        try {
            DatabaseMigrations.migrate(url);
        } catch (SQLException | FlywayException e) {
            throw new SQLException("Could not initialize Presswerk database " + path + ": " + e.getMessage(), e);
        }
    }

    public Connection connect() throws SQLException {
        return dataSource.getConnection();
    }

    @Singleton
    @Named("default")
    DataSource dataSource() {
        return dataSource;
    }
}
