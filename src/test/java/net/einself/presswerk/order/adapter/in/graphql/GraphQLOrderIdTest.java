package net.einself.presswerk.order.adapter.in.graphql;

import graphql.ExecutionResult;
import graphql.GraphQL;
import net.einself.presswerk.infrastructure.graphql.GraphQLFactory;
import net.einself.presswerk.order.application.port.in.CreateOrder;
import net.einself.presswerk.order.application.port.in.DeleteOrder;
import net.einself.presswerk.order.application.port.in.GetDashboard;
import net.einself.presswerk.order.application.port.in.GetOrder;
import net.einself.presswerk.order.application.port.in.GetQuickTargets;
import net.einself.presswerk.order.application.port.in.ListOrders;
import net.einself.presswerk.order.application.port.in.QuickUpdateOrderStatus;
import net.einself.presswerk.order.application.port.in.UpdateOrder;
import net.einself.presswerk.order.application.port.in.ValidateOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class GraphQLOrderIdTest {
    private static final List<Map<String, String>> NOT_FOUND = List.of(Map.of("field", "id", "code", "NOT_FOUND"));

    private final ObjectMapper json = new ObjectMapper();
    private final GetOrder getOrder = mock(GetOrder.class);
    private final ValidateOrder validateOrder = mock(ValidateOrder.class);
    private final UpdateOrder updateOrder = mock(UpdateOrder.class);
    private final DeleteOrder deleteOrder = mock(DeleteOrder.class);
    private final QuickUpdateOrderStatus quickUpdateOrderStatus = mock(QuickUpdateOrderStatus.class);
    private GraphQL graphQL;

    @BeforeEach
    void setupGraphQL() throws IOException {
        OrderGraphQLWiring orders = new OrderGraphQLWiring(
                new GetOrderDataFetcher(getOrder),
                new ListOrdersDataFetcher(mock(ListOrders.class)),
                new GetDashboardDataFetcher(mock(GetDashboard.class)),
                new GetQuickTargetsDataFetcher(mock(GetQuickTargets.class)),
                new ValidateOrderDataFetcher(validateOrder),
                new CreateOrderDataFetcher(mock(CreateOrder.class)),
                new UpdateOrderDataFetcher(updateOrder),
                new DeleteOrderDataFetcher(deleteOrder),
                new QuickUpdateOrderStatusDataFetcher(quickUpdateOrderStatus));
        graphQL = new GraphQLFactory().graphQL(List.of(orders), Runnable::run);
    }

    @ParameterizedTest
    @ValueSource(strings = {"42", "abc", "1-0-7000-8000-42"})
    void reportsNotFoundWhenQueryingInvalidOrderIds(String id) {
        // Arrange
        Map<String, Object> variables = Map.of("id", id);

        // Act
        String query = document("GraphQLOrderIdTest/reportsNotFoundWhenQueryingInvalidOrderIds/act");
        ExecutionResult lookup = graphQL.execute(input ->
                input.query(query).operationName("LookupInvalidId").variables(variables));

        // Assert
        JsonNode data = json.valueToTree(lookup.getData());
        assertThatJson(data).node("order").isNull();
        assertEquals(1, lookup.getErrors().size());
        assertEquals(List.of("order"), lookup.getErrors().getFirst().getPath());
        assertEquals("NOT_FOUND", lookup.getErrors().getFirst().getExtensions().get("code"));
        assertThatJson(data).node("validateOrder").isEqualTo(NOT_FOUND);
        verifyNoInteractions(getOrder, validateOrder);
    }

    @ParameterizedTest
    @ValueSource(strings = {"42", "abc", "1-0-7000-8000-42"})
    void reportsFieldErrorsWhenWritingInvalidOrderIds(String id) {
        // Arrange
        Map<String, Object> variables = Map.of("id", id);

        // Act
        String mutation = document("GraphQLOrderIdTest/reportsFieldErrorsWhenWritingInvalidOrderIds/act");
        ExecutionResult result = graphQL.execute(input ->
                input.query(mutation).operationName("WriteInvalidId").variables(variables));

        // Assert
        assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
        JsonNode writes = json.valueToTree(result.getData());
        for (String field : List.of("updateOrder", "quickUpdateStatus")) {
            assertThatJson(writes).node(field + ".order").isNull();
            assertThatJson(writes).node(field + ".errors").isEqualTo(NOT_FOUND);
        }
        assertThatJson(writes).node("deleteOrder.deleted").isEqualTo(false);
        assertThatJson(writes).node("deleteOrder.errors").isEqualTo(NOT_FOUND);
        verifyNoInteractions(updateOrder, deleteOrder, quickUpdateOrderStatus);
    }
}
