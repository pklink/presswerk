package net.einself.presswerk.graphql;

import graphql.ExecutionResult;
import graphql.GraphQL;
import io.micronaut.context.ApplicationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        // Arrange
        JsonNode defaults = json.readTree("""
                {"clientConfig":{"preferredLanguages":["en"],"currency":"EUR"}}
                """);

        // Act
        JsonNode withCallerDefaults = query("""
                {
                  clientConfig {
                    preferredLanguages(default: ["fr", "de"])
                    currency(default: "CAD")
                  }
                }
                """);
        JsonNode withoutCallerDefaults = query("{ clientConfig { preferredLanguages currency } }");

        // Assert
        assertEquals(defaults, withCallerDefaults);
        assertEquals(defaults, withoutCallerDefaults);
    }

    @Test
    void persistsClientConfigAcrossRestartsAndRejectsInvalidUpdates() {
        // Arrange
        String input = """
                {language: {value: "de", expectedVersion: "1"}, currency: {value: " usd ", expectedVersion: "1"}}
                """;

        // Act
        JsonNode saved = saveClientConfig(input);
        JsonNode invalidLanguage = saveClientConfig("{language: {value: \"fr\", expectedVersion: \"2\"}}");
        JsonNode unknownCurrency = saveClientConfig("{currency: {value: \"ZZZ\", expectedVersion: \"2\"}}");
        JsonNode nonAsciiCurrency = saveClientConfig("{currency: {value: \"ßP\", expectedVersion: \"2\"}}");
        stop();
        start();
        JsonNode persisted = query("{ clientConfig { preferredLanguages(default: [\"en\"]) currency(default: \"EUR\") } }");

        // Assert
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["de"],"currency":"USD","languageVersion":"2","currencyVersion":"2"},"errors":[]}
                """), saved);
        assertEquals(json.readTree("""
                [{"field":"language","code":"INVALID"}]
                """), invalidLanguage.path("errors"));
        JsonNode currencyError = json.readTree("""
                [{"field":"currency","code":"INVALID"}]
                """);
        assertEquals(currencyError, unknownCurrency.path("errors"));
        assertEquals(currencyError, nonAsciiCurrency.path("errors"));
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["de"],"currency":"USD"}}
                """), persisted);
    }

    @Test
    void acceptsIndependentChangesAndRollsBackOnAStaleSetting() {
        // Arrange
        JsonNode language = saveClientConfig("{language: {value: \"de\", expectedVersion: \"1\"}}");

        // Act
        JsonNode saved = saveClientConfig("{currency: {value: \"USD\", expectedVersion: \"1\"}}");
        JsonNode stale = saveClientConfig("""
                {language: {value: "en", expectedVersion: "2"}, currency: {value: "CAD", expectedVersion: "1"}}
                """);
        JsonNode invalidVersion = saveClientConfig("""
                {language: {value: "en", expectedVersion: "2"}, currency: {value: "CAD", expectedVersion: "oops"}}
                """);
        JsonNode persisted = query("""
                { clientConfig { preferredLanguages currency languageVersion currencyVersion } }
                """).path("clientConfig");

        // Assert
        assertTrue(language.path("errors").isEmpty());
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["de"],"currency":"USD","languageVersion":"2","currencyVersion":"2"},"errors":[]}
                """), saved);

        JsonNode staleError = json.readTree("""
                {"clientConfig":null,"errors":[{"field":"currency","code":"STALE_EDIT"}]}
                """);
        assertEquals(staleError, stale);
        assertEquals(staleError, invalidVersion);
        assertEquals(saved.path("clientConfig"), persisted);
    }

    private JsonNode saveClientConfig(String input) {
        return query("""
                mutation {
                  saveClientConfig(input: %s) {
                    clientConfig { preferredLanguages currency languageVersion currencyVersion }
                    errors { field code }
                  }
                }
                """.formatted(input)).path("saveClientConfig");
    }

    @Test
    void listsAndGroupsPreordersLikePhoenix() {
        // Arrange
        create("{artist: \"Zebra\", album: \"First\", releaseDate: \"2025-01-03\"}");
        create("{artist: \"a Band\", album: \"100%_ Hits\", releaseDate: \"2025-01-02\", status: \"shipped\"}");
        create("{artist: \"B Band\", album: \"100xx Hits\"}");
        create("{artist: \"C Band\", album: \"Done\", releaseDate: \"2025-02-01\", status: \"received\"}");
        create("{artist: \"D Band\", album: \"Gone\", releaseDate: \"2025-02-02\", status: \"cancelled\"}");
        create("{artist: \"E Band\", album: \"Later\", releaseDate: \"2025-03-01\"}");

        // Act
        JsonNode result = query("""
                {
                  byDate: preorders { album }
                  byArtist: preorders(sort: ARTIST) { album }
                  literal: preorders(q: " %_ ", status: SHIPPED) { album }
                  byArtistSubstring: preorders(q: " ZEBRA ") { album }
                  filtered: preorders(status: PREORDERED) { album }
                  dashboard { open received cancelled months { month preorders { album } } }
                }
                """);

        // Assert
        assertEquals(json.readTree("""
                {
                  "byDate":[{"album":"100%_ Hits"},{"album":"First"},{"album":"Done"},{"album":"Gone"},
                            {"album":"Later"},{"album":"100xx Hits"}],
                  "byArtist":[{"album":"100%_ Hits"},{"album":"100xx Hits"},{"album":"Done"},{"album":"Gone"},
                              {"album":"Later"},{"album":"First"}],
                  "literal":[{"album":"100%_ Hits"}],
                  "byArtistSubstring":[{"album":"First"}],
                  "filtered":[{"album":"First"},{"album":"Later"},{"album":"100xx Hits"}],
                  "dashboard":{"open":4,"received":1,"cancelled":1,"months":[
                    {"month":"2025-01-01","preorders":[{"album":"100%_ Hits"},{"album":"First"}]},
                    {"month":"2025-03-01","preorders":[{"album":"Later"}]}
                  ]}
                }
                """), result);
    }

    @Test
    void validationAndWritesReportTheSameFieldErrors() {
        // Arrange
        String invalid = "{album: \" \", status: \"unknown\", price: \"1.234\", releaseDate: \"2026-02-30\"}";
        JsonNode errors = json.readTree("""
                [{"field":"album","code":"REQUIRED"},{"field":"releaseDate","code":"INVALID"},
                 {"field":"status","code":"INVALID"},{"field":"price","code":"TOO_MANY_DECIMAL_PLACES"}]
                """);

        // Act
        JsonNode invalidPreview = query("{ validatePreorder(input: " + invalid + ") { field code } }")
                .path("validatePreorder");
        JsonNode rejected = query("mutation { createPreorder(input: " + invalid
                + ") { preorder { id } errors { field code } } }").path("createPreorder");
        JsonNode afterRejection = query("{ preorders { id } }").path("preorders");

        // Assert
        assertEquals(errors, invalidPreview);
        assertEquals(errors, rejected.path("errors"));
        assertTrue(rejected.path("preorder").isNull());
        assertTrue(afterRejection.isEmpty());

        // Arrange
        String id = create("{album: \"Original\", notes: \"Kept\", price: \"24.99\"}").asString();

        // Act
        JsonNode validation = query("""
                { validatePreorder(id: "%s", input: {album: "Preview", price: "1000000000"}) { field code } }
                """.formatted(id));
        JsonNode validPreview = query("""
                { validatePreorder(id: "%s", input: {album: "Preview"}) { field code } }
                """.formatted(id)).path("validatePreorder");
        JsonNode original = query("{ preorder(id: \"" + id + "\") { album notes price } }").path("preorder");

        // Assert
        assertEquals(json.readTree("""
                [{"field":"price","code":"OUT_OF_RANGE"}]
                """), validation.path("validatePreorder"));
        assertTrue(validPreview.isEmpty());
        assertEquals(json.readTree("""
                {"album":"Original","notes":"Kept","price":"24.99"}
                """), original);

        // Act
        JsonNode updated = query("""
                mutation {
                  updatePreorder(id: "%s", expectedVersion: "1", input: {album: " Changed ", price: null}) {
                    preorder { album notes price }
                    errors { field code }
                  }
                }
                """.formatted(id)).path("updatePreorder");

        // Assert
        assertTrue(updated.path("errors").isEmpty());
        assertEquals(json.readTree("""
                {"album":"Changed","notes":"Kept","price":null}
                """), updated.path("preorder"));

        // Act
        JsonNode deleted = query("mutation { deletePreorder(id: \"" + id
                + "\") { preorder { id } errors { field code } } }").path("deletePreorder");
        JsonNode afterDeletion = query("{ preorder(id: \"" + id + "\") { id } }").path("preorder");
        String repeatedDeletion = query("mutation { deletePreorder(id: \"" + id
                + "\") { errors { code } } }").at("/deletePreorder/errors/0/code").asString();

        // Assert
        assertEquals(id, deleted.at("/preorder/id").asString());
        assertTrue(afterDeletion.isNull());
        assertEquals("NOT_FOUND", repeatedDeletion);
    }

    @Test
    void reportsNotFoundForNonNumericPreorderIds() {
        // Arrange
        JsonNode notFound = json.readTree("""
                [{"field":"id","code":"NOT_FOUND"}]
                """);

        // Act
        ExecutionResult lookup = graphQL.execute("""
                { preorder(id: "abc") { id } }
                """);
        JsonNode validation = query("""
                { validatePreorder(id: "abc", input: {}) { field code } }
                """).path("validatePreorder");
        JsonNode writes = query("""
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
        assertTrue(json.<JsonNode>valueToTree(lookup.getData()).path("preorder").isNull());
        assertEquals(1, lookup.getErrors().size());
        assertEquals(List.of("preorder"), lookup.getErrors().getFirst().getPath());
        assertEquals("NOT_FOUND", lookup.getErrors().getFirst().getExtensions().get("code"));
        assertEquals(notFound, validation);
        for (String field : List.of("updatePreorder", "deletePreorder", "quickUpdateStatus")) {
            assertTrue(writes.path(field).path("preorder").isNull(), field);
            assertEquals(notFound, writes.path(field).path("errors"), field);
        }
    }

    @Test
    void validatesDuplicatesAndUsesTheCaseSensitiveIndexOnWrites() {
        // Arrange
        String id = create("{album: \"Record\"}").asString();
        String otherId = create("{album: \"record\"}").asString();
        JsonNode duplicate = json.readTree("""
                [{"field":"artist","code":"DUPLICATE"}]
                """);

        // Act
        JsonNode sameRecord = query("{ validatePreorder(id: \"" + id
                + "\", input: {album: \"Record\"}) { code } }").path("validatePreorder");
        JsonNode validation = query("""
                { validatePreorder(input: {artist: " ", album: "Record"}) { field code } }
                """).path("validatePreorder");
        JsonNode creation = query("""
                mutation { createPreorder(input: {artist: " ", album: "Record"}) { errors { field code } } }
                """).at("/createPreorder/errors");
        JsonNode update = query("""
                 mutation { updatePreorder(id: "%s", expectedVersion: "1", input: {album: "Record"}) {
                   errors { field code }
                 } }
                """.formatted(otherId)).at("/updatePreorder/errors");
        String persisted = query("{ preorder(id: \"" + otherId + "\") { album } }").at("/preorder/album").asString();

        // Assert
        assertTrue(sameRecord.isEmpty());
        assertEquals(duplicate, validation);
        assertEquals(duplicate, creation);
        assertEquals(duplicate, update);
        assertEquals("record", persisted);
    }

    @Test
    void rejectsAStaleEditWithoutSavingAnyOfItsFields() {
        // Arrange
        String id = create("{album: \"Two-tab edit\", price: \"24.99\"}").asString();
        String version = query("{ preorder(id: \"" + id + "\") { version } }").at("/preorder/version").asString();
        JsonNode saved = query("""
                mutation {
                  updatePreorder(id: "%s", expectedVersion: "%s", input: {price: "29.99"}) {
                    preorder { version }
                    errors { code }
                  }
                }
                """.formatted(id, version)).path("updatePreorder");

        // Act
        JsonNode stale = query("""
                mutation {
                  updatePreorder(id: "%s", expectedVersion: "%s", input: {price: "24.99", notes: "Draft"}) {
                    preorder { id }
                    errors { field code }
                  }
                }
                """.formatted(id, version)).path("updatePreorder");
        JsonNode persisted = query("{ preorder(id: \"" + id + "\") { price notes version } }").path("preorder");

        // Assert
        assertEquals("1", version);
        assertTrue(saved.path("errors").isEmpty());
        assertEquals("2", saved.at("/preorder/version").asString());
        assertEquals(json.readTree("""
                {"preorder":null,"errors":[{"field":"version","code":"STALE_EDIT"}]}
                """), stale);
        assertEquals(json.readTree("""
                {"price":"29.99","notes":null,"version":"2"}
                """), persisted);
    }

    @Test
    void competingInsertsCannotBothSaveTheSameAlbumWithoutAnArtist() {
        // Arrange
        String create = """
                mutation { createPreorder(input: {album: "Same album"}) { preorder { id } errors { field code } } }
                """;

        // Act
        CompletableFuture<ExecutionResult> first = graphQL.executeAsync(input -> input.query(create));
        CompletableFuture<ExecutionResult> second = graphQL.executeAsync(input -> input.query(create));
        List<ExecutionResult> completed = Stream.of(first.join(), second.join()).toList();
        JsonNode persisted = query("{ preorders { id } }").path("preorders");

        // Assert
        List<JsonNode> results = completed.stream().map(result -> {
            assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
            return json.<JsonNode>valueToTree(result.getData()).path("createPreorder");
        }).toList();
        assertEquals(1, results.stream().filter(result -> result.path("errors").isEmpty()).count());
        assertEquals(1, results.stream().filter(result -> "DUPLICATE".equals(result.at("/errors/0/code").asString()))
                .count());
        assertEquals(1, persisted.size());
    }

    @Test
    void quickStatusChangesRejectStaleTabsAndInvalidTransitions() {
        // Arrange
        String id = create("{album: \"In transit\", price: \"15.99\"}").asString();
        String directId = create("{album: \"Arrived directly\"}").asString();

        // Act
        JsonNode initial = query("{ preorder(id: \"" + id + "\") { status quickTargets } }").path("preorder");
        JsonNode shipped = quickUpdate(id, "PREORDERED", "SHIPPED");
        JsonNode stale = quickUpdate(id, "PREORDERED", "RECEIVED");
        String afterStale = query("{ preorder(id: \"" + id + "\") { status } }").at("/preorder/status").asString();
        JsonNode invalid = quickUpdate(id, "SHIPPED", "CANCELLED");
        JsonNode received = quickUpdate(id, "SHIPPED", "RECEIVED");
        JsonNode reopened = quickUpdate(id, "RECEIVED", "SHIPPED");
        JsonNode direct = quickUpdate(directId, "PREORDERED", "RECEIVED");

        // Assert
        assertEquals("PREORDERED", initial.path("status").asString());
        assertEquals(json.readTree("[\"SHIPPED\",\"RECEIVED\"]"), initial.path("quickTargets"));

        assertTrue(shipped.path("errors").isEmpty());
        assertEquals("SHIPPED", shipped.at("/preorder/status").asString());
        assertEquals(json.readTree("[\"RECEIVED\"]"), shipped.at("/preorder/quickTargets"));

        assertTrue(stale.path("preorder").isNull());
        assertEquals(json.readTree("""
                [{"field":"status","code":"CONFLICT"}]
                """), stale.path("errors"));
        assertEquals("SHIPPED", afterStale);

        assertEquals(json.readTree("""
                [{"field":"status","code":"INVALID_TRANSITION"}]
                """), invalid.path("errors"));
        assertTrue(received.path("errors").isEmpty());
        assertEquals("RECEIVED", received.at("/preorder/status").asString());
        assertEquals(json.readTree("[]"), received.at("/preorder/quickTargets"));
        assertEquals("15.99", received.at("/preorder/price").asString());
        assertEquals("INVALID_TRANSITION", reopened.at("/errors/0/code").asString());
        assertEquals("RECEIVED", direct.at("/preorder/status").asString());
    }

    private JsonNode quickUpdate(String id, String expected, String target) {
        return query("""
                mutation {
                  quickUpdateStatus(id: "%s", expectedStatus: %s, targetStatus: %s) {
                    preorder { status price quickTargets }
                    errors { field code }
                  }
                }
                """.formatted(id, expected, target)).path("quickUpdateStatus");
    }

    private JsonNode create(String input) {
        JsonNode result = query("mutation { createPreorder(input: " + input
                + ") { preorder { id } errors { field code } } }").path("createPreorder");
        assertTrue(result.path("errors").isEmpty(), result::toString);
        return result.at("/preorder/id");
    }

    private JsonNode query(String document) {
        ExecutionResult result = graphQL.execute(document);
        assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
        return json.valueToTree(result.getData());
    }
}
