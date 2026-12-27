package net.einself.presswerk.graphql;

import graphql.ExecutionResult;
import graphql.GraphQL;
import net.einself.presswerk.preorder.Preorders;
import net.einself.presswerk.settings.ClientConfigRepository;
import net.einself.presswerk.settings.CurrencyValidator;
import net.einself.presswerk.settings.LanguageValidator;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class GraphQLPreorderIdTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void reportsNotFoundForNonNumericPreorderIds() throws IOException {
        // Arrange
        Preorders preorders = mock(Preorders.class);
        ClientConfigDataFetchers clientConfig = new ClientConfigDataFetchers(
                mock(ClientConfigRepository.class), new LanguageValidator(), new CurrencyValidator());
        GraphQL graphQL = new GraphQLFactory().graphQL(new PreorderDataFetchers(preorders), clientConfig, Runnable::run);
        JsonNode notFound = json.readTree("""
                [{"field":"id","code":"NOT_FOUND"}]
                """);

        // Act
        ExecutionResult lookup = graphQL.execute("""
                {
                  preorder(id: "abc") { id }
                  validatePreorder(id: "abc", input: {}) { field code }
                }
                """);
        ExecutionResult mutation = graphQL.execute("""
                mutation {
                  updatePreorder(id: "abc", expectedVersion: "1", input: {}) { preorder { id } errors { field code } }
                  deletePreorder(id: "abc") { preorder { id } errors { field code } }
                  quickUpdateStatus(id: "abc", expectedStatus: PREORDERED, targetStatus: SHIPPED) {
                    preorder { id }
                    errors { field code }
                  }
                }
                """);

        // Assert
        JsonNode queries = json.valueToTree(lookup.getData());
        assertTrue(queries.path("preorder").isNull());
        assertEquals(1, lookup.getErrors().size());
        assertEquals(List.of("preorder"), lookup.getErrors().getFirst().getPath());
        assertEquals("NOT_FOUND", lookup.getErrors().getFirst().getExtensions().get("code"));
        assertEquals(notFound, queries.path("validatePreorder"));

        assertTrue(mutation.getErrors().isEmpty(), () -> mutation.getErrors().toString());
        JsonNode writes = json.valueToTree(mutation.getData());
        for (String field : List.of("updatePreorder", "deletePreorder", "quickUpdateStatus")) {
            assertTrue(writes.path(field).path("preorder").isNull(), field);
            assertEquals(notFound, writes.path(field).path("errors"), field);
        }
        verifyNoInteractions(preorders);
    }
}
