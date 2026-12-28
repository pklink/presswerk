package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.ExecutionResult;
import graphql.GraphQL;
import net.einself.presswerk.infrastructure.graphql.GraphQLFactory;
import net.einself.presswerk.preorder.application.port.in.CreatePreorder;
import net.einself.presswerk.preorder.application.port.in.DeletePreorder;
import net.einself.presswerk.preorder.application.port.in.GetDashboard;
import net.einself.presswerk.preorder.application.port.in.GetPreorder;
import net.einself.presswerk.preorder.application.port.in.GetQuickTargets;
import net.einself.presswerk.preorder.application.port.in.ListPreorders;
import net.einself.presswerk.preorder.application.port.in.QuickUpdatePreorderStatus;
import net.einself.presswerk.preorder.application.port.in.UpdatePreorder;
import net.einself.presswerk.preorder.application.port.in.ValidatePreorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.document;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

@Tag("integration")
class GraphQLPreorderIdTest {
    private static final List<Map<String, String>> NOT_FOUND = List.of(Map.of("field", "id", "code", "NOT_FOUND"));

    private final ObjectMapper json = new ObjectMapper();
    private final GetPreorder getPreorder = mock(GetPreorder.class);
    private final ValidatePreorder validatePreorder = mock(ValidatePreorder.class);
    private final UpdatePreorder updatePreorder = mock(UpdatePreorder.class);
    private final DeletePreorder deletePreorder = mock(DeletePreorder.class);
    private final QuickUpdatePreorderStatus quickUpdatePreorderStatus = mock(QuickUpdatePreorderStatus.class);
    private GraphQL graphQL;

    @BeforeEach
    void setupGraphQL() throws IOException {
        PreorderGraphQLWiring preorders = new PreorderGraphQLWiring(
                new GetPreorderDataFetcher(getPreorder),
                new ListPreordersDataFetcher(mock(ListPreorders.class)),
                new GetDashboardDataFetcher(mock(GetDashboard.class)),
                new GetQuickTargetsDataFetcher(mock(GetQuickTargets.class)),
                new ValidatePreorderDataFetcher(validatePreorder),
                new CreatePreorderDataFetcher(mock(CreatePreorder.class)),
                new UpdatePreorderDataFetcher(updatePreorder),
                new DeletePreorderDataFetcher(deletePreorder),
                new QuickUpdatePreorderStatusDataFetcher(quickUpdatePreorderStatus));
        graphQL = new GraphQLFactory().graphQL(List.of(preorders), Runnable::run);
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
        JsonNode data = json.valueToTree(lookup.getData());
        assertThatJson(data).node("preorder").isNull();
        assertEquals(1, lookup.getErrors().size());
        assertEquals(List.of("preorder"), lookup.getErrors().getFirst().getPath());
        assertEquals("NOT_FOUND", lookup.getErrors().getFirst().getExtensions().get("code"));
        assertThatJson(data).node("validatePreorder").isEqualTo(NOT_FOUND);
        verifyNoInteractions(getPreorder, validatePreorder);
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
        verifyNoInteractions(updatePreorder, deletePreorder, quickUpdatePreorderStatus);
    }
}
