package net.einself.presswerk.infrastructure.database;

import io.micronaut.context.ApplicationContext;
import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.CreateOrder;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.in.GetClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
class PostgresDatabaseTest {
    @Test
    void initializesFreshDatabase() throws Exception {
        // Arrange
        try (TestDatabase database = new TestDatabase();
             ApplicationContext context = ApplicationContext.run(database.properties())) {
            // Act
            OrderWriteResult first = context.getBean(CreateOrder.class).execute(Map.of("album", "First order"));

            // Assert
            assertEquals(1, first.order().id());
        }
    }

    @Test
    void settingsWithoutAStoredRowUseTheDefaultAndCanBeSaved() throws Exception {
        // Arrange
        try (TestDatabase database = new TestDatabase();
             ApplicationContext context = ApplicationContext.run(database.properties())) {
            try (Connection connection = database.connect();
                 Statement sql = connection.createStatement()) {
                sql.executeUpdate("DELETE FROM client_config WHERE key = 'currency'");
            }
            GetClientConfig getClientConfig = context.getBean(GetClientConfig.class);
            SaveClientConfig saveClientConfig = context.getBean(SaveClientConfig.class);

            // Act
            ClientConfig.Setting defaultCurrency = getClientConfig.execute().currency();
            ClientConfig.WriteResult saved = saveClientConfig.execute(null, new SaveClientConfig.Edit("USD", "0"));
            ClientConfig.WriteResult stale = saveClientConfig.execute(null, new SaveClientConfig.Edit("CAD", "0"));
            ClientConfig.Setting persisted = getClientConfig.execute().currency();

            // Assert
            assertEquals(new ClientConfig.Setting("EUR", 0), defaultCurrency);
            assertEquals(new ClientConfig.Setting("USD", 1), saved.clientConfig().currency());
            assertEquals(ErrorCode.STALE_EDIT, stale.errors().getFirst().code());
            assertEquals(new ClientConfig.Setting("USD", 1), persisted);
        }
    }
}
