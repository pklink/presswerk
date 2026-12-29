package net.einself.presswerk.settings.adapter.out.postgresql;

import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;
import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.GenericRepository;

import java.util.List;

@JdbcRepository(dialect = Dialect.POSTGRES)
interface ClientConfigRepository extends GenericRepository<ClientConfigRepository.Row, String> {
    @MappedEntity("client_config")
    record Row(@Id String key, String value, long version) {}

    List<Row> findAll();

    @Query("""
            INSERT INTO client_config (key, value, version) VALUES (:key, :value, 1)
            ON CONFLICT(key) DO NOTHING
            """)
    int insertSetting(String key, String value);

    @Query("""
            UPDATE client_config SET value = :value, version = version + 1
            WHERE key = :key AND version = :expectedVersion
            """)
    int updateSetting(String key, String value, long expectedVersion);
}
