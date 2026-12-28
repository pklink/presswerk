package net.einself.presswerk.settings;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SaveClientConfigTest {
    @Test
    void normalizesCurrencyBeforeSavingAndReturnsTheDefaultLanguage() {
        // Arrange
        ClientConfigStore store = mock(ClientConfigStore.class);
        ClientConfig.Setting currency = new ClientConfig.Setting("USD", 1);
        when(store.save(List.of(new ClientConfig.Change("currency", "USD", 0))))
                .thenReturn(new ClientConfigStore.SaveResult(Map.of("currency", currency), null));
        SaveClientConfig saveClientConfig = new SaveClientConfig(store);

        // Act
        ClientConfig.WriteResult result = saveClientConfig.execute(null, new SaveClientConfig.Edit(" usd ", "0"));

        // Assert
        ClientConfig expected = new ClientConfig(new ClientConfig.Setting("en", 0), currency);
        assertEquals(new ClientConfig.WriteResult(expected, List.of()), result);
    }
}
