package net.einself.presswerk.infrastructure.graphql;

import graphql.ExecutionResult;
import graphql.GraphQL;
import io.micronaut.context.ApplicationContext;
import net.einself.presswerk.infrastructure.database.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.document;
import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.response;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class GraphQLApiTest {
    @AutoClose private TestDatabase database;
    private final ObjectMapper json = new ObjectMapper();
    private ApplicationContext context;
    private GraphQL graphQL;

    @BeforeEach
    void setUp() throws SQLException {
        database = new TestDatabase();
        start();
    }

    private void start() {
        context = ApplicationContext.run(database.properties());
        graphQL = context.getBean(GraphQL.class);
    }

    @AfterEach
    void stop() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void returnsInstallationDefaultsEvenWhenTheCallerSuppliesDefaults() {
        // Act
        String act = document("GraphQLApiTest/returnsInstallationDefaultsEvenWhenTheCallerSuppliesDefaults/act");
        JsonNode withCallerDefaults = execute(act, "ClientConfigWithDefaults",
                Map.of("languages", List.of("fr", "de"), "currency", "CAD"));
        JsonNode withoutCallerDefaults = execute(act, "ClientConfig", Map.of());

        // Assert
        String defaults = response("GraphQLApiTest/returnsInstallationDefaultsEvenWhenTheCallerSuppliesDefaults/assert");
        assertThatJson(withCallerDefaults).isEqualTo(defaults);
        assertThatJson(withoutCallerDefaults).isEqualTo(defaults);
    }

    @Test
    void persistsClientConfigAcrossRestarts() {
        // Arrange
        Map<String, Object> input = Map.of(
                "language", Map.of("value", "de", "expectedVersion", "1"),
                "currency", Map.of("value", " usd ", "expectedVersion", "1"));

        // Act
        String act = document("GraphQLApiTest/persistsClientConfigAcrossRestarts/act");
        JsonNode saved = saveClientConfig(act, input);
        stop();
        start();
        JsonNode persisted = execute(act, "ClientConfigWithDefaults",
                Map.of("languages", List.of("en"), "currency", "EUR"));

        // Assert
        assertThatJson(saved).isEqualTo(response("GraphQLApiTest/persistsClientConfigAcrossRestarts/assert-saved"));
        assertThatJson(persisted).isEqualTo(response("GraphQLApiTest/persistsClientConfigAcrossRestarts/assert-persisted"));
    }

    @ParameterizedTest
    @CsvSource({"language, fr", "currency, ZZZ", "currency, ßP"})
    void rejectsInvalidClientConfigChangesWithoutSaving(String field, String value) {
        // Arrange
        String arrange = document("GraphQLApiTest/rejectsInvalidClientConfigChangesWithoutSaving/arrange");
        JsonNode original = execute(arrange, "VersionedClientConfig", Map.of());

        // Act
        String act = document("GraphQLApiTest/rejectsInvalidClientConfigChangesWithoutSaving/act");
        JsonNode rejected = saveClientConfig(act, Map.of(field, Map.of("value", value, "expectedVersion", "1")));
        JsonNode persisted = execute(act, "VersionedClientConfig", Map.of());

        // Assert
        assertThatJson(rejected).node("errors").isEqualTo(List.of(Map.of("field", field, "code", "INVALID")));
        assertThatJson(persisted).isEqualTo(original);
    }

    @Test
    void acceptsIndependentClientConfigChanges() {
        // Arrange
        String arrange = document("GraphQLApiTest/acceptsIndependentClientConfigChanges/arrange");
        JsonNode language = saveClientConfig(arrange, Map.of("language", Map.of("value", "de", "expectedVersion", "1")));

        // Act
        String act = document("GraphQLApiTest/acceptsIndependentClientConfigChanges/act");
        JsonNode saved = saveClientConfig(act, Map.of("currency", Map.of("value", "USD", "expectedVersion", "1")));
        JsonNode persisted = execute(act, "VersionedClientConfig", Map.of()).path("clientConfig");

        // Assert
        assertThatJson(language).node("errors").isArray().isEmpty();
        assertThatJson(saved).isEqualTo(response("GraphQLApiTest/acceptsIndependentClientConfigChanges/assert"));
        assertThatJson(persisted).isEqualTo(saved.path("clientConfig"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "oops"})
    void rollsBackClientConfigChangesWithAStaleOrInvalidVersion(String currencyVersion) {
        // Arrange
        String arrange = document("GraphQLApiTest/rollsBackClientConfigChangesWithAStaleOrInvalidVersion/arrange");
        JsonNode saved = saveClientConfig(arrange, Map.of(
                "language", Map.of("value", "de", "expectedVersion", "1"),
                "currency", Map.of("value", "USD", "expectedVersion", "1")));

        // Act
        String act = document("GraphQLApiTest/rollsBackClientConfigChangesWithAStaleOrInvalidVersion/act");
        JsonNode rejected = saveClientConfig(act, Map.of(
                "language", Map.of("value", "en", "expectedVersion", "2"),
                "currency", Map.of("value", "CAD", "expectedVersion", currencyVersion)));
        JsonNode persisted = execute(act, "VersionedClientConfig", Map.of()).path("clientConfig");

        // Assert
        assertThatJson(saved)
                .isEqualTo(response("GraphQLApiTest/rollsBackClientConfigChangesWithAStaleOrInvalidVersion/assert-saved"));
        assertThatJson(rejected)
                .isEqualTo(response("GraphQLApiTest/rollsBackClientConfigChangesWithAStaleOrInvalidVersion/assert-rejected"));
        assertThatJson(persisted).isEqualTo(saved.path("clientConfig"));
    }

    private JsonNode saveClientConfig(String operations, Map<String, Object> input) {
        return execute(operations, "SaveClientConfig", Map.of("input", input)).path("saveClientConfig");
    }

    @Test
    void listsAndGroupsOrdersByReleaseMonth() {
        // Arrange
        String arrange = document("GraphQLApiTest/listsAndGroupsOrdersByReleaseMonth/arrange");
        create(arrange, Map.of("artist", "Zebra", "album", "First", "releaseDate", "2025-01-03"));
        create(arrange, Map.of("artist", "a Band", "album", "100%_ Hits", "releaseDate", "2025-01-02",
                "status", "shipped", "preorder", true));
        create(arrange, Map.of("artist", "B Band", "album", "100xx Hits"));
        create(arrange, Map.of("artist", "C Band", "album", "Done", "releaseDate", "2025-02-01", "status", "received"));
        create(arrange, Map.of("artist", "D Band", "album", "Gone", "releaseDate", "2025-02-02", "status", "cancelled"));
        create(arrange, Map.of("artist", "E Band", "album", "Later", "releaseDate", "2025-03-01"));

        // Act
        String act = document("GraphQLApiTest/listsAndGroupsOrdersByReleaseMonth/act");
        JsonNode result = execute(act, "OrdersAndDashboard", Map.of());

        // Assert
        assertThatJson(result).isEqualTo(response("GraphQLApiTest/listsAndGroupsOrdersByReleaseMonth/assert"));
    }

    @Test
    void preservesIsoYearZeroInOrderDates() {
        // Arrange
        String act = document("GraphQLApiTest/preservesIsoYearZeroInOrderDates/act");
        Map<String, Object> input = Map.of("album", "Calendar test", "orderedAt", "0000-02-29", "releaseDate", "0001-01-01");

        // Act
        JsonNode result = execute(act, "CreateOrder", Map.of("input", input)).path("createOrder");

        // Assert
        assertThatJson(result).node("errors").isArray().isEmpty();
        assertThatJson(result).node("order.orderedAt").isStringEqualTo("0000-02-29");
        assertThatJson(result).node("order.releaseDate").isStringEqualTo("0001-01-01");
    }

    @Test
    void validationAndWritesReportTheSameFieldErrors() {
        // Arrange
        Map<String, Object> invalid = Map.of(
                "album", " ", "status", "unknown", "notes", "A\0B", "price", "1.234", "releaseDate", "2026-02-30");

        // Act
        String act = document("GraphQLApiTest/validationAndWritesReportTheSameFieldErrors/act");
        JsonNode invalidPreview = execute(act, "ValidateOrder", Map.of("input", invalid)).path("validateOrder");
        JsonNode rejected = execute(act, "CreateOrder", Map.of("input", invalid)).path("createOrder");
        JsonNode afterRejection = execute(act, "OrderIds", Map.of()).path("orders");

        // Assert
        String errors = response("GraphQLApiTest/validationAndWritesReportTheSameFieldErrors/assert");
        assertThatJson(invalidPreview).isEqualTo(errors);
        assertThatJson(rejected).node("errors").isEqualTo(errors);
        assertThatJson(rejected).node("order").isNull();
        assertThatJson(afterRejection).isArray().isEmpty();
    }

    @Test
    void validatesEditsWithoutChangingTheOrder() {
        // Arrange
        String arrange = document("GraphQLApiTest/validatesEditsWithoutChangingTheOrder/arrange");
        String id = create(arrange, Map.of("album", "Original", "notes", "Kept", "price", "24.90")).asString();

        // Act
        String act = document("GraphQLApiTest/validatesEditsWithoutChangingTheOrder/act");
        JsonNode validation = execute(act, "ValidateOrder",
                Map.of("id", id, "input", Map.of("album", "Preview", "price", "1000000000")));
        JsonNode validPreview = execute(act, "ValidateOrder",
                Map.of("id", id, "input", Map.of("album", "Preview"))).path("validateOrder");
        JsonNode original = execute(act, "OrderDetails", Map.of("id", id)).path("order");

        // Assert
        assertThatJson(validation).node("validateOrder")
                .isEqualTo(List.of(Map.of("field", "price", "code", "OUT_OF_RANGE")));
        assertThatJson(validPreview).isArray().isEmpty();
        assertThatJson(original).isEqualTo(response("GraphQLApiTest/validatesEditsWithoutChangingTheOrder/assert"));
    }

    @Test
    void updatesOrderAndClearsPrice() {
        // Arrange
        String arrange = document("GraphQLApiTest/updatesOrderAndClearsPrice/arrange");
        String id = create(arrange, Map.of("album", "Original", "notes", "Kept", "price", "24.99")).asString();
        Map<String, Object> changes = new HashMap<>();
        changes.put("album", " Changed ");
        changes.put("price", null);

        // Act
        String act = document("GraphQLApiTest/updatesOrderAndClearsPrice/act");
        JsonNode updated = execute(act, "UpdateOrderDetails",
                Map.of("id", id, "version", "1", "input", changes)).path("updateOrder");

        // Assert
        assertThatJson(updated).node("errors").isArray().isEmpty();
        assertThatJson(updated).node("order").isEqualTo(response("GraphQLApiTest/updatesOrderAndClearsPrice/assert"));
    }

    @Test
    void acceptsAnEmptyOrderUpdateWithoutIncrementingTheVersion() {
        // Arrange
        String arrange = document("GraphQLApiTest/acceptsAnEmptyOrderUpdateWithoutIncrementingTheVersion/arrange");
        String id = create(arrange, Map.of("album", "Original")).asString();

        // Act
        String act = document("GraphQLApiTest/acceptsAnEmptyOrderUpdateWithoutIncrementingTheVersion/act");
        JsonNode updated = execute(act, "UpdateOrder",
                Map.of("id", id, "version", "1")).path("updateOrder");

        // Assert
        assertThatJson(updated).node("errors").isArray().isEmpty();
        assertThatJson(updated).node("order.version").isStringEqualTo("1");
    }

    @Test
    void deletesOrderAndAlsoSucceedsOnRetry() {
        // Arrange
        String arrange = document("GraphQLApiTest/deletesOrderAndAlsoSucceedsOnRetry/arrange");
        String id = create(arrange, Map.of("album", "To delete")).asString();

        // Act
        String act = document("GraphQLApiTest/deletesOrderAndAlsoSucceedsOnRetry/act");
        JsonNode deleted = execute(act, "DeleteOrder", Map.of("id", id)).path("deleteOrder");
        JsonNode afterDeletion = execute(act, "OrderById", Map.of("id", id));
        JsonNode repeatedDeletion = execute(act, "DeleteOrder", Map.of("id", id));

        // Assert
        assertThatJson(deleted).isEqualTo(Map.of("deleted", true, "errors", List.of()));
        assertThatJson(afterDeletion).node("order").isNull();
        assertThatJson(repeatedDeletion).node("deleteOrder").isEqualTo(deleted);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "Artist")
    void acceptsDuplicatesInValidationAndWrites(String artist) {
        // Arrange
        String album = "Record";
        Map<String, Object> firstOrder = new HashMap<>(Map.of("album", album));
        firstOrder.put("artist", artist);
        Map<String, Object> otherOrder = new HashMap<>(firstOrder);
        otherOrder.put("album", "Other record");
        String arrange = document("GraphQLApiTest/acceptsDuplicatesInValidationAndWrites/arrange");
        String id = create(arrange, firstOrder).asString();
        String otherId = create(arrange, otherOrder).asString();

        // Act
        String act = document("GraphQLApiTest/acceptsDuplicatesInValidationAndWrites/act");
        Map<String, Object> edit = Map.of("album", album);
        JsonNode createValidation = execute(act, "ValidateOrder", Map.of("input", firstOrder)).path("validateOrder");
        JsonNode editValidation = execute(act, "ValidateOrder", Map.of("id", otherId, "input", edit))
                .path("validateOrder");
        JsonNode creation = execute(act, "CreateOrder", Map.of("input", firstOrder)).path("createOrder");
        JsonNode update = execute(act, "UpdateOrder",
                Map.of("id", otherId, "version", "1", "input", edit)).path("updateOrder");
        JsonNode original = execute(act, "OrderDetails", Map.of("id", id)).path("order");
        JsonNode persisted = execute(act, "OrderDetails", Map.of("id", otherId)).path("order");

        // Assert
        assertThatJson(createValidation).isArray().isEmpty();
        assertThatJson(editValidation).isArray().isEmpty();
        assertThatJson(creation).node("errors").isArray().isEmpty();
        String createdId = creation.at("/order/id").asString();
        assertTrue(!createdId.isBlank());
        assertNotEquals(id, createdId);
        assertNotEquals(otherId, createdId);
        assertThatJson(update).node("errors").isArray().isEmpty();
        assertThatJson(original).node("version").isStringEqualTo("1");
        assertThatJson(persisted).node("album").isStringEqualTo(album);
        assertThatJson(persisted).node("version").isStringEqualTo("2");
    }

    @Test
    void rejectsAStaleEditWithoutSavingAnyOfItsFields() {
        // Arrange
        String arrange = document("GraphQLApiTest/rejectsAStaleEditWithoutSavingAnyOfItsFields/arrange");
        String id = create(arrange, Map.of("album", "Two-tab edit", "price", "24.99")).asString();
        String version = execute(arrange, "OrderVersion", Map.of("id", id)).at("/order/version").asString();
        JsonNode saved = execute(arrange, "UpdateOrder",
                Map.of("id", id, "version", version, "input", Map.of("price", "29.99"))).path("updateOrder");

        // Act
        String act = document("GraphQLApiTest/rejectsAStaleEditWithoutSavingAnyOfItsFields/act");
        JsonNode stale = execute(act, "UpdateOrder",
                Map.of("id", id, "version", version, "input", Map.of("price", "24.99", "notes", "Draft")))
                .path("updateOrder");
        JsonNode persisted = execute(act, "VersionedOrderDetails", Map.of("id", id)).path("order");

        // Assert
        assertEquals("1", version);
        assertThatJson(saved).node("errors").isArray().isEmpty();
        assertThatJson(saved).node("order.version").isStringEqualTo("2");
        assertThatJson(stale)
                .isEqualTo(response("GraphQLApiTest/rejectsAStaleEditWithoutSavingAnyOfItsFields/assert-rejected"));
        assertThatJson(persisted)
                .isEqualTo(response("GraphQLApiTest/rejectsAStaleEditWithoutSavingAnyOfItsFields/assert-persisted"));
    }

    @Test
    void competingEditsWithTheSameVersionCannotBothSave() {
        // Arrange
        String arrange = document("GraphQLApiTest/competingEditsWithTheSameVersionCannotBothSave/arrange");
        String id = create(arrange, Map.of("album", "Original")).asString();

        // Act
        String act = document("GraphQLApiTest/competingEditsWithTheSameVersionCannotBothSave/act");
        CompletableFuture<ExecutionResult> first = graphQL.executeAsync(input -> input.query(act)
                .operationName("UpdateOrder").variables(Map.of("id", id, "album", "First edit")));
        CompletableFuture<ExecutionResult> second = graphQL.executeAsync(input -> input.query(act)
                .operationName("UpdateOrder").variables(Map.of("id", id, "album", "Second edit")));
        List<ExecutionResult> completed = List.of(first.join(), second.join());
        JsonNode persisted = execute(act, "OrderById", Map.of("id", id)).path("order");

        // Assert
        List<JsonNode> results = completed.stream().map(result -> {
            assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
            return json.valueToTree(result.getData()).path("updateOrder");
        }).toList();
        assertEquals(1, results.stream().filter(result -> result.path("order").equals(persisted)).count());
        assertEquals(1, results.stream().filter(result -> "STALE_EDIT".equals(result.at("/errors/0/code").asString()))
                .count());
        assertThatJson(persisted).node("version").isStringEqualTo("2");
    }

    @Test
    void concurrentInsertsSaveTheSameAlbumAsSeparateOrders() {
        // Arrange
        Map<String, Object> variables = Map.of("input", Map.of("album", "Same album"));

        // Act
        String act = document("GraphQLApiTest/concurrentInsertsSaveTheSameAlbumAsSeparateOrders/act");
        CompletableFuture<JsonNode> first = CompletableFuture.supplyAsync(() -> execute(act, "CreateOrder", variables));
        CompletableFuture<JsonNode> second = CompletableFuture.supplyAsync(() -> execute(act, "CreateOrder", variables));
        List<JsonNode> results = Stream.of(first.join(), second.join()).map(result -> result.path("createOrder")).toList();
        JsonNode persisted = execute(act, "OrderIds", Map.of()).path("orders");

        // Assert
        results.forEach(result -> assertThatJson(result).node("errors").isArray().isEmpty());
        String firstId = results.getFirst().at("/order/id").asString();
        String secondId = results.getLast().at("/order/id").asString();
        assertNotEquals(firstId, secondId);
        assertThatJson(persisted).isArray().containsExactlyInAnyOrder(
                Map.of("id", firstId), Map.of("id", secondId));
    }

    @Test
    void advancesQuickStatusAndReportsTheAvailableActions() {
        // Arrange
        String arrange = document("GraphQLApiTest/advancesQuickStatusAndReportsTheAvailableActions/arrange");
        String id = create(arrange, Map.of("album", "In transit", "price", "15.99")).asString();

        // Act
        String act = document("GraphQLApiTest/advancesQuickStatusAndReportsTheAvailableActions/act");
        JsonNode initial = execute(act, "OrderStatus", Map.of("id", id)).path("order");
        JsonNode shipped = quickUpdate(act, id, "ORDERED", "SHIPPED");
        JsonNode received = quickUpdate(act, id, "SHIPPED", "RECEIVED");

        // Assert
        assertThatJson(initial).node("status").isStringEqualTo("ORDERED");
        assertThatJson(initial).node("quickTargets").isArray().containsExactly("SHIPPED", "RECEIVED");

        assertThatJson(shipped).node("errors").isArray().isEmpty();
        assertThatJson(shipped).node("order.status").isStringEqualTo("SHIPPED");
        assertThatJson(shipped).node("order.quickTargets").isArray().containsExactly("RECEIVED");

        assertThatJson(received).node("errors").isArray().isEmpty();
        assertThatJson(received).node("order.status").isStringEqualTo("RECEIVED");
        assertThatJson(received).node("order.quickTargets").isArray().isEmpty();
        assertThatJson(received).node("order.price").isStringEqualTo("15.99");
    }

    @Test
    void canMarkAnOrderAsReceivedDirectly() {
        // Arrange
        String arrange = document("GraphQLApiTest/canMarkAnOrderAsReceivedDirectly/arrange");
        String id = create(arrange, Map.of("album", "Arrived directly")).asString();

        // Act
        String act = document("GraphQLApiTest/canMarkAnOrderAsReceivedDirectly/act");
        JsonNode direct = quickUpdate(act, id, "ORDERED", "RECEIVED");

        // Assert
        assertThatJson(direct).node("order.status").isStringEqualTo("RECEIVED");
    }

    @Test
    void rejectsQuickStatusChangesFromAStaleTab() {
        // Arrange
        String arrange = document("GraphQLApiTest/rejectsQuickStatusChangesFromAStaleTab/arrange");
        String id = create(arrange, Map.of("album", "In transit")).asString();
        quickUpdate(arrange, id, "ORDERED", "SHIPPED");

        // Act
        String act = document("GraphQLApiTest/rejectsQuickStatusChangesFromAStaleTab/act");
        JsonNode stale = quickUpdate(act, id, "ORDERED", "RECEIVED");
        JsonNode persisted = execute(act, "OrderStatus", Map.of("id", id));

        // Assert
        assertThatJson(stale).node("order").isNull();
        assertThatJson(stale).node("errors").isEqualTo(List.of(Map.of("field", "status", "code", "CONFLICT")));
        assertThatJson(persisted).node("order.status").isStringEqualTo("SHIPPED");
    }

    @ParameterizedTest
    @CsvSource({"SHIPPED, CANCELLED", "RECEIVED, SHIPPED"})
    void rejectsInvalidQuickStatusTransitions(String current, String target) {
        // Arrange
        String arrange = document("GraphQLApiTest/rejectsInvalidQuickStatusTransitions/arrange");
        String id = create(arrange, Map.of("album", "In transit", "status", current)).asString();

        // Act
        String act = document("GraphQLApiTest/rejectsInvalidQuickStatusTransitions/act");
        JsonNode rejected = quickUpdate(act, id, current, target);

        // Assert
        assertThatJson(rejected).node("errors")
                .isEqualTo(List.of(Map.of("field", "status", "code", "INVALID_TRANSITION")));
    }

    private JsonNode quickUpdate(String operations, String id, String expected, String target) {
        return execute(operations, "QuickUpdateStatus", Map.of("id", id, "expected", expected, "target", target))
                .path("quickUpdateStatus");
    }

    private JsonNode create(String operations, Map<String, Object> input) {
        JsonNode result = execute(operations, "CreateOrder", Map.of("input", input)).path("createOrder");
        assertThatJson(result).node("errors").isArray().isEmpty();
        return result.at("/order/id");
    }

    private JsonNode execute(String document, String operation, Map<String, Object> variables) {
        ExecutionResult result = graphQL.execute(input -> input
                .query(document)
                .operationName(operation)
                .variables(variables));
        assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
        return json.valueToTree(result.getData());
    }
}
