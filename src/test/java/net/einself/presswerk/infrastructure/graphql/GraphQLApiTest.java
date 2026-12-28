package net.einself.presswerk.infrastructure.graphql;

import graphql.ExecutionResult;
import graphql.GraphQL;
import io.micronaut.context.ApplicationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.document;
import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.response;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class GraphQLApiTest {
    @TempDir Path temp;
    private final ObjectMapper json = new ObjectMapper();
    private ApplicationContext context;
    private GraphQL graphQL;

    @BeforeEach
    void start() {
        context = ApplicationContext.run(Map.of("presswerk.database-path", temp.resolve("preorders.db").toString()));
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
    void listsAndGroupsPreordersLikePhoenix() {
        // Arrange
        String arrange = document("GraphQLApiTest/listsAndGroupsPreordersLikePhoenix/arrange");
        create(arrange, Map.of("artist", "Zebra", "album", "First", "releaseDate", "2025-01-03"));
        create(arrange, Map.of("artist", "a Band", "album", "100%_ Hits", "releaseDate", "2025-01-02", "status", "shipped"));
        create(arrange, Map.of("artist", "B Band", "album", "100xx Hits"));
        create(arrange, Map.of("artist", "C Band", "album", "Done", "releaseDate", "2025-02-01", "status", "received"));
        create(arrange, Map.of("artist", "D Band", "album", "Gone", "releaseDate", "2025-02-02", "status", "cancelled"));
        create(arrange, Map.of("artist", "E Band", "album", "Later", "releaseDate", "2025-03-01"));

        // Act
        String act = document("GraphQLApiTest/listsAndGroupsPreordersLikePhoenix/act");
        JsonNode result = execute(act, "PreordersAndDashboard", Map.of());

        // Assert
        assertThatJson(result).isEqualTo(response("GraphQLApiTest/listsAndGroupsPreordersLikePhoenix/assert"));
    }

    @Test
    void validationAndWritesReportTheSameFieldErrors() {
        // Arrange
        Map<String, Object> invalid = Map.of(
                "album", " ", "status", "unknown", "price", "1.234", "releaseDate", "2026-02-30");

        // Act
        String act = document("GraphQLApiTest/validationAndWritesReportTheSameFieldErrors/act");
        JsonNode invalidPreview = execute(act, "ValidatePreorder", Map.of("input", invalid)).path("validatePreorder");
        JsonNode rejected = execute(act, "CreatePreorder", Map.of("input", invalid)).path("createPreorder");
        JsonNode afterRejection = execute(act, "PreorderIds", Map.of()).path("preorders");

        // Assert
        String errors = response("GraphQLApiTest/validationAndWritesReportTheSameFieldErrors/assert");
        assertThatJson(invalidPreview).isEqualTo(errors);
        assertThatJson(rejected).node("errors").isEqualTo(errors);
        assertThatJson(rejected).node("preorder").isNull();
        assertThatJson(afterRejection).isArray().isEmpty();
    }

    @Test
    void validatesEditsWithoutChangingThePreorder() {
        // Arrange
        String arrange = document("GraphQLApiTest/validatesEditsWithoutChangingThePreorder/arrange");
        String id = create(arrange, Map.of("album", "Original", "notes", "Kept", "price", "24.99")).asString();

        // Act
        String act = document("GraphQLApiTest/validatesEditsWithoutChangingThePreorder/act");
        JsonNode validation = execute(act, "ValidatePreorder",
                Map.of("id", id, "input", Map.of("album", "Preview", "price", "1000000000")));
        JsonNode validPreview = execute(act, "ValidatePreorder",
                Map.of("id", id, "input", Map.of("album", "Preview"))).path("validatePreorder");
        JsonNode original = execute(act, "PreorderDetails", Map.of("id", id)).path("preorder");

        // Assert
        assertThatJson(validation).node("validatePreorder")
                .isEqualTo(List.of(Map.of("field", "price", "code", "OUT_OF_RANGE")));
        assertThatJson(validPreview).isArray().isEmpty();
        assertThatJson(original).isEqualTo(response("GraphQLApiTest/validatesEditsWithoutChangingThePreorder/assert"));
    }

    @Test
    void updatesPreorderAndClearsPrice() {
        // Arrange
        String arrange = document("GraphQLApiTest/updatesPreorderAndClearsPrice/arrange");
        String id = create(arrange, Map.of("album", "Original", "notes", "Kept", "price", "24.99")).asString();
        Map<String, Object> changes = new HashMap<>();
        changes.put("album", " Changed ");
        changes.put("price", null);

        // Act
        String act = document("GraphQLApiTest/updatesPreorderAndClearsPrice/act");
        JsonNode updated = execute(act, "UpdatePreorderDetails",
                Map.of("id", id, "version", "1", "input", changes)).path("updatePreorder");

        // Assert
        assertThatJson(updated).node("errors").isArray().isEmpty();
        assertThatJson(updated).node("preorder").isEqualTo(response("GraphQLApiTest/updatesPreorderAndClearsPrice/assert"));
    }

    @Test
    void acceptsAnEmptyPreorderUpdateWithoutIncrementingTheVersion() {
        // Arrange
        String arrange = document("GraphQLApiTest/acceptsAnEmptyPreorderUpdateWithoutIncrementingTheVersion/arrange");
        String id = create(arrange, Map.of("album", "Original")).asString();

        // Act
        String act = document("GraphQLApiTest/acceptsAnEmptyPreorderUpdateWithoutIncrementingTheVersion/act");
        JsonNode updated = execute(act, "UpdatePreorder",
                Map.of("id", id, "version", "1")).path("updatePreorder");

        // Assert
        assertThatJson(updated).node("errors").isArray().isEmpty();
        assertThatJson(updated).node("preorder.version").isStringEqualTo("1");
    }

    @Test
    void deletesPreorderAndAlsoSucceedsOnRetry() {
        // Arrange
        String arrange = document("GraphQLApiTest/deletesPreorderAndAlsoSucceedsOnRetry/arrange");
        String id = create(arrange, Map.of("album", "To delete")).asString();

        // Act
        String act = document("GraphQLApiTest/deletesPreorderAndAlsoSucceedsOnRetry/act");
        JsonNode deleted = execute(act, "DeletePreorder", Map.of("id", id)).path("deletePreorder");
        JsonNode afterDeletion = execute(act, "PreorderById", Map.of("id", id));
        JsonNode repeatedDeletion = execute(act, "DeletePreorder", Map.of("id", id));

        // Assert
        assertThatJson(deleted).isEqualTo(Map.of("deleted", true, "errors", List.of()));
        assertThatJson(afterDeletion).node("preorder").isNull();
        assertThatJson(repeatedDeletion).node("deletePreorder").isEqualTo(deleted);
    }

    @Test
    void reportsDuplicatesInValidationAndWrites() {
        // Arrange
        String arrange = document("GraphQLApiTest/reportsDuplicatesInValidationAndWrites/arrange");
        String id = create(arrange, Map.of("album", "Record")).asString();
        String otherId = create(arrange, Map.of("album", "record")).asString();
        List<Map<String, String>> duplicate = List.of(Map.of("field", "artist", "code", "DUPLICATE"));
        Map<String, Object> input = Map.of("input", Map.of("artist", " ", "album", "Record"));

        // Act
        String act = document("GraphQLApiTest/reportsDuplicatesInValidationAndWrites/act");
        JsonNode sameRecord = execute(act, "ValidatePreorder",
                Map.of("id", id, "input", Map.of("album", "Record"))).path("validatePreorder");
        JsonNode validation = execute(act, "ValidatePreorder", input).path("validatePreorder");
        JsonNode creation = execute(act, "CreatePreorder", input).at("/createPreorder/errors");
        JsonNode update = execute(act, "UpdatePreorder",
                Map.of("id", otherId, "version", "1", "input", Map.of("album", "Record"))).at("/updatePreorder/errors");
        JsonNode persisted = execute(act, "PreorderAlbum", Map.of("id", otherId));

        // Assert
        assertThatJson(sameRecord).isArray().isEmpty();
        assertThatJson(validation).isEqualTo(duplicate);
        assertThatJson(creation).isEqualTo(duplicate);
        assertThatJson(update).isEqualTo(duplicate);
        assertThatJson(persisted).node("preorder.album").isStringEqualTo("record");
    }

    @Test
    void rejectsAStaleEditWithoutSavingAnyOfItsFields() {
        // Arrange
        String arrange = document("GraphQLApiTest/rejectsAStaleEditWithoutSavingAnyOfItsFields/arrange");
        String id = create(arrange, Map.of("album", "Two-tab edit", "price", "24.99")).asString();
        String version = execute(arrange, "PreorderVersion", Map.of("id", id)).at("/preorder/version").asString();
        JsonNode saved = execute(arrange, "UpdatePreorder",
                Map.of("id", id, "version", version, "input", Map.of("price", "29.99"))).path("updatePreorder");

        // Act
        String act = document("GraphQLApiTest/rejectsAStaleEditWithoutSavingAnyOfItsFields/act");
        JsonNode stale = execute(act, "UpdatePreorder",
                Map.of("id", id, "version", version, "input", Map.of("price", "24.99", "notes", "Draft")))
                .path("updatePreorder");
        JsonNode persisted = execute(act, "VersionedPreorderDetails", Map.of("id", id)).path("preorder");

        // Assert
        assertEquals("1", version);
        assertThatJson(saved).node("errors").isArray().isEmpty();
        assertThatJson(saved).node("preorder.version").isStringEqualTo("2");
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
                .operationName("UpdatePreorder").variables(Map.of("id", id, "album", "First edit")));
        CompletableFuture<ExecutionResult> second = graphQL.executeAsync(input -> input.query(act)
                .operationName("UpdatePreorder").variables(Map.of("id", id, "album", "Second edit")));
        List<ExecutionResult> completed = List.of(first.join(), second.join());
        JsonNode persisted = execute(act, "PreorderById", Map.of("id", id)).path("preorder");

        // Assert
        List<JsonNode> results = completed.stream().map(result -> {
            assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
            return json.valueToTree(result.getData()).path("updatePreorder");
        }).toList();
        assertEquals(1, results.stream().filter(result -> result.path("preorder").equals(persisted)).count());
        assertEquals(1, results.stream().filter(result -> "STALE_EDIT".equals(result.at("/errors/0/code").asString()))
                .count());
        assertThatJson(persisted).node("version").isStringEqualTo("2");
    }

    @Test
    void competingInsertsCannotBothSaveTheSameAlbumWithoutAnArtist() {
        // Arrange
        Map<String, Object> variables = Map.of("input", Map.of("album", "Same album"));

        // Act
        String act = document("GraphQLApiTest/competingInsertsCannotBothSaveTheSameAlbumWithoutAnArtist/act");
        CompletableFuture<ExecutionResult> first = graphQL.executeAsync(input ->
                input.query(act).operationName("CreatePreorder").variables(variables));
        CompletableFuture<ExecutionResult> second = graphQL.executeAsync(input ->
                input.query(act).operationName("CreatePreorder").variables(variables));
        List<ExecutionResult> completed = Stream.of(first.join(), second.join()).toList();
        JsonNode persisted = execute(act, "PreorderIds", Map.of()).path("preorders");

        // Assert
        List<JsonNode> results = completed.stream().map(result -> {
            assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
            return json.valueToTree(result.getData()).path("createPreorder");
        }).toList();
        assertEquals(1, results.stream().filter(result -> result.path("errors").isEmpty()).count());
        assertEquals(1, results.stream().filter(result -> "DUPLICATE".equals(result.at("/errors/0/code").asString()))
                .count());
        assertThatJson(persisted).isArray().hasSize(1);
    }

    @Test
    void advancesQuickStatusAndReportsTheAvailableActions() {
        // Arrange
        String arrange = document("GraphQLApiTest/advancesQuickStatusAndReportsTheAvailableActions/arrange");
        String id = create(arrange, Map.of("album", "In transit", "price", "15.99")).asString();

        // Act
        String act = document("GraphQLApiTest/advancesQuickStatusAndReportsTheAvailableActions/act");
        JsonNode initial = execute(act, "PreorderStatus", Map.of("id", id)).path("preorder");
        JsonNode shipped = quickUpdate(act, id, "PREORDERED", "SHIPPED");
        JsonNode received = quickUpdate(act, id, "SHIPPED", "RECEIVED");

        // Assert
        assertThatJson(initial).node("status").isStringEqualTo("PREORDERED");
        assertThatJson(initial).node("quickTargets").isArray().containsExactly("SHIPPED", "RECEIVED");

        assertThatJson(shipped).node("errors").isArray().isEmpty();
        assertThatJson(shipped).node("preorder.status").isStringEqualTo("SHIPPED");
        assertThatJson(shipped).node("preorder.quickTargets").isArray().containsExactly("RECEIVED");

        assertThatJson(received).node("errors").isArray().isEmpty();
        assertThatJson(received).node("preorder.status").isStringEqualTo("RECEIVED");
        assertThatJson(received).node("preorder.quickTargets").isArray().isEmpty();
        assertThatJson(received).node("preorder.price").isStringEqualTo("15.99");
    }

    @Test
    void canMarkAPreorderAsReceivedDirectly() {
        // Arrange
        String arrange = document("GraphQLApiTest/canMarkAPreorderAsReceivedDirectly/arrange");
        String id = create(arrange, Map.of("album", "Arrived directly")).asString();

        // Act
        String act = document("GraphQLApiTest/canMarkAPreorderAsReceivedDirectly/act");
        JsonNode direct = quickUpdate(act, id, "PREORDERED", "RECEIVED");

        // Assert
        assertThatJson(direct).node("preorder.status").isStringEqualTo("RECEIVED");
    }

    @Test
    void rejectsQuickStatusChangesFromAStaleTab() {
        // Arrange
        String arrange = document("GraphQLApiTest/rejectsQuickStatusChangesFromAStaleTab/arrange");
        String id = create(arrange, Map.of("album", "In transit")).asString();
        quickUpdate(arrange, id, "PREORDERED", "SHIPPED");

        // Act
        String act = document("GraphQLApiTest/rejectsQuickStatusChangesFromAStaleTab/act");
        JsonNode stale = quickUpdate(act, id, "PREORDERED", "RECEIVED");
        JsonNode persisted = execute(act, "PreorderStatus", Map.of("id", id));

        // Assert
        assertThatJson(stale).node("preorder").isNull();
        assertThatJson(stale).node("errors").isEqualTo(List.of(Map.of("field", "status", "code", "CONFLICT")));
        assertThatJson(persisted).node("preorder.status").isStringEqualTo("SHIPPED");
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
        JsonNode result = execute(operations, "CreatePreorder", Map.of("input", input)).path("createPreorder");
        assertThatJson(result).node("errors").isArray().isEmpty();
        return result.at("/preorder/id");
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
