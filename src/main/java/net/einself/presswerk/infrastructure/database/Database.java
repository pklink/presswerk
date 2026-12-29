package net.einself.presswerk.infrastructure.database;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Value;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import org.flywaydb.core.Flyway;
import org.postgresql.ds.PGSimpleDataSource;

import javax.sql.DataSource;

@Context
@Factory
class Database {
    private final PGSimpleDataSource dataSource;

    Database(@Value("${presswerk.database-url}") String url,
             @Value("${presswerk.database-user}") String user,
             @Value("${presswerk.database-password}") String password) {
        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(url);
        dataSource.setUser(user);
        dataSource.setPassword(password);
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration/postgresql").load().migrate();
    }

    @Singleton
    @Named("default")
    DataSource dataSource() {
        return dataSource;
    }
}
