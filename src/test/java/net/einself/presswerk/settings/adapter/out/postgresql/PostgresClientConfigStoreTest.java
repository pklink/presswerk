package net.einself.presswerk.settings.adapter.out.postgresql;

import io.micronaut.transaction.TransactionCallback;
import io.micronaut.transaction.TransactionOperations;
import io.micronaut.transaction.TransactionStatus;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.out.ClientConfigStore.Change;
import net.einself.presswerk.settings.application.port.out.ClientConfigStore.SaveResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostgresClientConfigStoreTest {
    private final ClientConfigRepository repository = mock(ClientConfigRepository.class);
    private final TransactionOperations<Connection> transactions = mock();
    private final TransactionStatus<Connection> status = mock();
    private final PostgresClientConfigStore store = new PostgresClientConfigStore(repository, transactions);

    @BeforeEach
    void runWriteCallback() {
        when(transactions.<SaveResult>executeWrite(any())).thenAnswer(invocation -> {
            TransactionCallback<Connection, SaveResult> callback = invocation.getArgument(0);
            return callback.apply(status);
        });
    }

    @Test
    void loadsSettingsWithTheirValuesAndVersions() {
        // Arrange
        when(repository.findAll()).thenReturn(List.of(
                new ClientConfigRepository.Row("language", "de", 2),
                new ClientConfigRepository.Row("currency", "EUR", 5)));

        // Act
        Map<String, ClientConfig.Setting> settings = store.load();

        // Assert
        assertEquals(Map.of(
                "language", new ClientConfig.Setting("de", 2),
                "currency", new ClientConfig.Setting("EUR", 5)), settings);
    }

    @Test
    void savesNewAndExistingSettingsBeforeReadingTheSnapshot() {
        // Arrange
        when(repository.insertSetting("language", "de")).thenReturn(1);
        when(repository.updateSetting("currency", "USD", 4)).thenReturn(1);
        when(repository.findAll()).thenReturn(List.of(
                new ClientConfigRepository.Row("language", "de", 1),
                new ClientConfigRepository.Row("currency", "USD", 5)));
        List<Change> changes = List.of(new Change("language", "de", 0), new Change("currency", "USD", 4));

        // Act
        SaveResult result = store.save(changes);

        // Assert
        assertEquals(new SaveResult(Map.of(
                "language", new ClientConfig.Setting("de", 1),
                "currency", new ClientConfig.Setting("USD", 5)), null), result);
        InOrder writes = inOrder(repository);
        writes.verify(repository).insertSetting("language", "de");
        writes.verify(repository).updateSetting("currency", "USD", 4);
        writes.verify(repository).findAll();
        verify(status, never()).setRollbackOnly();
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 4})
    void marksTheWriteForRollbackAndStopsAtTheStaleSetting(long expectedVersion) {
        // Arrange
        when(repository.insertSetting("language", "de")).thenReturn(1);
        if (expectedVersion == 0) {
            when(repository.insertSetting("currency", "USD")).thenReturn(0);
        } else {
            when(repository.updateSetting("currency", "USD", expectedVersion)).thenReturn(0);
        }
        List<Change> changes = List.of(
                new Change("language", "de", 0),
                new Change("currency", "USD", expectedVersion),
                new Change("language", "en", 1));

        // Act
        SaveResult result = store.save(changes);

        // Assert
        assertEquals(new SaveResult(Map.of(), "currency"), result);
        verify(status).setRollbackOnly();
        verify(repository, never()).updateSetting("language", "en", 1);
        verify(repository, never()).findAll();
    }
}
