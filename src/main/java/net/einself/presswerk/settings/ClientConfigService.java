package net.einself.presswerk.settings;

import io.micronaut.transaction.TransactionOperations;
import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;

import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Singleton
public class ClientConfigService {
    private final ClientConfigRepository repository;
    private final TransactionOperations<Connection> transactions;

    ClientConfigService(ClientConfigRepository repository, TransactionOperations<Connection> transactions) {
        this.repository = repository;
        this.transactions = transactions;
    }

    public ClientConfig clientConfig() {
        Map<String, ClientConfig.Setting> settings = new HashMap<>();
        for (ClientConfigRepository.Row row : repository.findAll()) {
            settings.put(row.key(), new ClientConfig.Setting(row.value(), row.version()));
        }
        return new ClientConfig(settings.getOrDefault("language", ClientConfig.DEFAULT_LANGUAGE),
                settings.getOrDefault("currency", ClientConfig.DEFAULT_CURRENCY));
    }

    public ClientConfig.WriteResult saveClientConfig(List<ClientConfig.Change> changes) {
        return transactions.executeWrite(status -> {
            for (ClientConfig.Change change : changes) {
                int updated = change.expectedVersion() == 0
                        ? repository.insertSetting(change.key(), change.value())
                        : repository.updateSetting(change.key(), change.value(), change.expectedVersion());
                if (updated != 1) {
                    status.setRollbackOnly();
                    FieldError error = new FieldError(change.key(), ErrorCode.STALE_EDIT);
                    return new ClientConfig.WriteResult(null, List.of(error));
                }
            }
            return new ClientConfig.WriteResult(clientConfig(), List.of());
        });
    }
}
