package net.einself.presswerk.settings.adapter.out.postgresql;

import io.micronaut.transaction.TransactionOperations;
import jakarta.inject.Singleton;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.out.ClientConfigStore;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SecondaryAdapter
@Singleton
class PostgresClientConfigStore implements ClientConfigStore {
    private final ClientConfigRepository repository;
    private final TransactionOperations<Connection> transactions;

    PostgresClientConfigStore(ClientConfigRepository repository, TransactionOperations<Connection> transactions) {
        this.repository = repository;
        this.transactions = transactions;
    }

    @Override
    public Map<String, ClientConfig.Setting> load() {
        Map<String, ClientConfig.Setting> settings = new HashMap<>();

        for (ClientConfigRepository.Row row : repository.findAll()) {
            settings.put(row.key(), new ClientConfig.Setting(row.value(), row.version()));
        }

        return settings;
    }

    @Override
    public SaveResult save(List<Change> changes) {
        return transactions.executeWrite(status -> {
            for (Change change : changes) {
                int affectedRows = applyChange(change);
                if (affectedRows != 1) {
                    status.setRollbackOnly();
                    return new SaveResult(Map.of(), change.key());
                }
            }

            return new SaveResult(load(), null);
        });
    }

    private int applyChange(Change change) {
        if (change.expectedVersion() == 0) {
            return repository.insertSetting(change.key(), change.value());
        }

        return repository.updateSetting(change.key(), change.value(), change.expectedVersion());
    }
}
