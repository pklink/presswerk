package net.einself.presswerk.graphql;

import graphql.ExecutionResult;
import graphql.GraphQL;
import net.einself.presswerk.preorder.Preorders;
import net.einself.presswerk.settings.ClientConfigRepository;
import net.einself.presswerk.settings.CurrencyValidator;
import net.einself.presswerk.settings.LanguageValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static net.einself.presswerk.graphql.GraphQLFixtures.document;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

@Tag("integration")
class GraphQLPreorderIdTest {
    private static final List<Map<String, String>> NOT_FOUND = List.of(Map.of("field", "id", "code", "NOT_FOUND"));

    private final ObjectMapper json = new ObjectMapper();
    private final Preorders preorders = mock(Preorders.class);
    private GraphQL graphQL;

    @BeforeEach
    void setupGraphQL() throws IOException {
        ClientConfigDataFetchers clientConfig = new ClientConfigDataFetchers(
                mock(ClientConfigRepository.class), new LanguageValidator(), new CurrencyValidator());
        graphQL = new GraphQLFactory().graphQL(new PreorderDataFetchers(preorders), clientConfig, Runnable::run);
    }

    @Test
    void reportsNotFoundWhenQueryingNonNumericPreorderIds() {
        // Arrange
        Map<String, Object> variables = Map.of("id", "abc");

        // Act
        String query = document("GraphQLPreorderIdTest/reportsNotFoundWhenQueryingNonNumericPreorderIds/act");
        ExecutionResult lookup = graphQL.execute(input ->
                input.query(query).operationName("LookupInvalidId").variables(variables));

        // Assert
        JsonNode queries = json.valueToTree(lookup.getData());
        assertThatJson(queries).node("preorder").isNull();
        assertEquals(1, lookup.getErrors().size());
        assertEquals(List.of("preorder"), lookup.getErrors().getFirst().getPath());
        assertEquals("NOT_FOUND", lookup.getErrors().getFirst().getExtensions().get("code"));
        assertThatJson(queries).node("validatePreorder").isEqualTo(NOT_FOUND);
        verifyNoInteractions(preorders);
    }

    @Test
    void reportsFieldErrorsWhenWritingNonNumericPreorderIds() {
        // Arrange
        Map<String, Object> variables = Map.of("id", "abc");

        // Act
        String mutation = document("GraphQLPreorderIdTest/reportsFieldErrorsWhenWritingNonNumericPreorderIds/act");
        ExecutionResult result = graphQL.execute(input ->
                input.query(mutation).operationName("WriteInvalidId").variables(variables));

        // Assert
        assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
        JsonNode writes = json.valueToTree(result.getData());
        for (String field : List.of("updatePreorder", "quickUpdateStatus")) {
            assertThatJson(writes).node(field + ".preorder").isNull();
            assertThatJson(writes).node(field + ".errors").isEqualTo(NOT_FOUND);
        }
        assertThatJson(writes).node("deletePreorder.deleted").isEqualTo(false);
        assertThatJson(writes).node("deletePreorder.errors").isEqualTo(NOT_FOUND);
        verifyNoInteractions(preorders);
    }
}
