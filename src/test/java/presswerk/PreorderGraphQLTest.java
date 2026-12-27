package presswerk;

import graphql.GraphQL;
import io.micronaut.context.ApplicationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreorderGraphQLTest {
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
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["en"],"currency":"EUR"}}
                """), query("""
                {
                  clientConfig {
                    preferredLanguages(default: ["fr", "de"])
                    currency(default: "CAD")
                  }
                }
                """));
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["en"],"currency":"EUR"}}
                """), query("{ clientConfig { preferredLanguages currency } }"));
    }

    @Test
    void persistsClientConfigAcrossRestartsAndRejectsInvalidUpdates() {
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["de"],"currency":"USD","languageVersion":"2","currencyVersion":"2"},"errors":[]}
                """), saveClientConfig("""
                {language: {value: "de", expectedVersion: "1"}, currency: {value: " usd ", expectedVersion: "1"}}
                """));
        assertEquals(json.readTree("""
                [{"field":"language","code":"INVALID"}]
                """), saveClientConfig("{language: {value: \"fr\", expectedVersion: \"2\"}}").path("errors"));
        assertEquals(json.readTree("""
                [{"field":"currency","code":"INVALID"}]
                """), saveClientConfig("{currency: {value: \"ZZZ\", expectedVersion: \"2\"}}").path("errors"));
        assertEquals(json.readTree("""
                [{"field":"currency","code":"INVALID"}]
                """), saveClientConfig("{currency: {value: \"ßP\", expectedVersion: \"2\"}}").path("errors"));

        stop();
        start();
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["de"],"currency":"USD"}}
                """), query("{ clientConfig { preferredLanguages(default: [\"en\"]) currency(default: \"EUR\") } }"));
    }

    @Test
    void acceptsIndependentChangesAndRollsBackOnAStaleSetting() {
        assertTrue(saveClientConfig("{language: {value: \"de\", expectedVersion: \"1\"}}").path("errors").isEmpty());
        var saved = saveClientConfig("{currency: {value: \"USD\", expectedVersion: \"1\"}}");
        assertEquals(json.readTree("""
                {"clientConfig":{"preferredLanguages":["de"],"currency":"USD","languageVersion":"2","currencyVersion":"2"},"errors":[]}
                """), saved);

        assertEquals(json.readTree("""
                {"clientConfig":null,"errors":[{"field":"currency","code":"STALE_EDIT"}]}
                """), saveClientConfig("""
                {language: {value: "en", expectedVersion: "2"}, currency: {value: "CAD", expectedVersion: "1"}}
                """));
        assertEquals(json.readTree("""
                {"clientConfig":null,"errors":[{"field":"currency","code":"STALE_EDIT"}]}
                """), saveClientConfig("""
                {language: {value: "en", expectedVersion: "2"}, currency: {value: "CAD", expectedVersion: "oops"}}
                """));
        assertEquals(saved.path("clientConfig"), query("""
                { clientConfig { preferredLanguages currency languageVersion currencyVersion } }
                """).path("clientConfig"));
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
        create("{artist: \"Zebra\", album: \"First\", releaseDate: \"2025-01-03\"}");
        create("{artist: \"a Band\", album: \"100%_ Hits\", releaseDate: \"2025-01-02\", status: \"shipped\"}");
        create("{artist: \"B Band\", album: \"100xx Hits\"}");
        create("{artist: \"C Band\", album: \"Done\", releaseDate: \"2025-02-01\", status: \"received\"}");
        create("{artist: \"D Band\", album: \"Gone\", releaseDate: \"2025-02-02\", status: \"cancelled\"}");
        create("{artist: \"E Band\", album: \"Later\", releaseDate: \"2025-03-01\"}");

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
                """), query("""
                {
                  byDate: preorders { album }
                  byArtist: preorders(sort: ARTIST) { album }
                  literal: preorders(q: " %_ ", status: SHIPPED) { album }
                  byArtistSubstring: preorders(q: " ZEBRA ") { album }
                  filtered: preorders(status: PREORDERED) { album }
                  dashboard { open received cancelled months { month preorders { album } } }
                }
                """));
    }

    @Test
    void validationAndWritesReportTheSameFieldErrors() {
        String invalid = "{album: \" \", status: \"unknown\", price: \"1.234\", releaseDate: \"2026-02-30\"}";
        var errors = json.readTree("""
                [{"field":"album","code":"REQUIRED"},{"field":"releaseDate","code":"INVALID"},
                 {"field":"status","code":"INVALID"},{"field":"price","code":"TOO_MANY_DECIMAL_PLACES"}]
                """);
        assertEquals(errors, query("{ validatePreorder(input: " + invalid + ") { field code } }")
                .path("validatePreorder"));
        var rejected = query("mutation { createPreorder(input: " + invalid
                + ") { preorder { id } errors { field code } } }").path("createPreorder");
        assertEquals(errors, rejected.path("errors"));
        assertTrue(rejected.path("preorder").isNull());
        assertTrue(query("{ preorders { id } }").path("preorders").isEmpty());

        String id = create("{album: \"Original\", notes: \"Kept\", price: \"24.99\"}").asString();
        var validation = query("""
                { validatePreorder(id: "%s", input: {album: "Preview", price: "1000000000"}) { field code } }
                """.formatted(id));
        assertEquals(json.readTree("""
                [{"field":"price","code":"OUT_OF_RANGE"}]
                """), validation.path("validatePreorder"));
        assertTrue(query("""
                { validatePreorder(id: "%s", input: {album: "Preview"}) { field code } }
                """.formatted(id)).path("validatePreorder").isEmpty());
        assertEquals(json.readTree("""
                {"album":"Original","notes":"Kept","price":"24.99"}
                """), query("{ preorder(id: \"" + id + "\") { album notes price } }").path("preorder"));

        var updated = query("""
                mutation {
                  updatePreorder(id: "%s", expectedVersion: "1", input: {album: " Changed ", price: null}) {
                    preorder { album notes price }
                    errors { field code }
                  }
                }
                """.formatted(id)).path("updatePreorder");
        assertTrue(updated.path("errors").isEmpty());
        assertEquals(json.readTree("""
                {"album":"Changed","notes":"Kept","price":null}
                """), updated.path("preorder"));

        var deleted = query("mutation { deletePreorder(id: \"" + id
                + "\") { preorder { id } errors { field code } } }").path("deletePreorder");
        assertEquals(id, deleted.at("/preorder/id").asString());
        assertTrue(query("{ preorder(id: \"" + id + "\") { id } }").path("preorder").isNull());
        assertEquals("NOT_FOUND", query("mutation { deletePreorder(id: \"" + id
                + "\") { errors { code } } }").at("/deletePreorder/errors/0/code").asString());
    }

    @Test
    void validatesDuplicatesAndUsesTheCaseSensitiveIndexOnWrites() {
        String id = create("{album: \"Record\"}").asString();
        String otherId = create("{album: \"record\"}").asString();
        assertTrue(query("{ validatePreorder(id: \"" + id
                + "\", input: {album: \"Record\"}) { code } }").path("validatePreorder").isEmpty());

        var duplicate = json.readTree("""
                [{"field":"artist","code":"DUPLICATE"}]
                """);
        assertEquals(duplicate, query("""
                { validatePreorder(input: {artist: " ", album: "Record"}) { field code } }
                """).path("validatePreorder"));
        assertEquals(duplicate, query("""
                mutation { createPreorder(input: {artist: " ", album: "Record"}) { errors { field code } } }
                """).at("/createPreorder/errors"));
        assertEquals(duplicate, query("""
                 mutation { updatePreorder(id: "%s", expectedVersion: "1", input: {album: "Record"}) {
                   errors { field code }
                 } }
                """.formatted(otherId)).at("/updatePreorder/errors"));
        assertEquals("record", query("{ preorder(id: \"" + otherId + "\") { album } }")
                .at("/preorder/album").asString());
    }

    @Test
    void rejectsAStaleEditWithoutSavingAnyOfItsFields() {
        String id = create("{album: \"Two-tab edit\", price: \"24.99\"}").asString();
        String version = query("{ preorder(id: \"" + id + "\") { version } }").at("/preorder/version").asString();
        assertEquals("1", version);
        var saved = query("""
                mutation {
                  updatePreorder(id: "%s", expectedVersion: "%s", input: {price: "29.99"}) {
                    preorder { version }
                    errors { code }
                  }
                }
                """.formatted(id, version)).path("updatePreorder");
        assertTrue(saved.path("errors").isEmpty());
        assertEquals("2", saved.at("/preorder/version").asString());

        assertEquals(json.readTree("""
                {"preorder":null,"errors":[{"field":"version","code":"STALE_EDIT"}]}
                """), query("""
                mutation {
                  updatePreorder(id: "%s", expectedVersion: "%s", input: {price: "24.99", notes: "Draft"}) {
                    preorder { id }
                    errors { field code }
                  }
                }
                """.formatted(id, version)).path("updatePreorder"));
        assertEquals(json.readTree("""
                {"price":"29.99","notes":null,"version":"2"}
                """), query("{ preorder(id: \"" + id + "\") { price notes version } }").path("preorder"));
    }

    @Test
    void competingInsertsCannotBothSaveTheSameAlbumWithoutAnArtist() {
        String create = """
                mutation { createPreorder(input: {album: "Same album"}) { preorder { id } errors { field code } } }
                """;
        var first = graphQL.executeAsync(input -> input.query(create));
        var second = graphQL.executeAsync(input -> input.query(create));
        var results = Stream.of(first.join(), second.join()).map(result -> {
            assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
            return json.<JsonNode>valueToTree(result.getData()).path("createPreorder");
        }).toList();
        assertEquals(1, results.stream().filter(result -> result.path("errors").isEmpty()).count());
        assertEquals(1, results.stream().filter(result -> "DUPLICATE".equals(result.at("/errors/0/code").asString()))
                .count());
        assertEquals(1, query("{ preorders { id } }").path("preorders").size());
    }

    @Test
    void quickStatusChangesRejectStaleTabsAndInvalidTransitions() {
        String id = create("{album: \"In transit\", price: \"15.99\"}").asString();
        var initial = query("{ preorder(id: \"" + id + "\") { status quickTargets } }").path("preorder");
        assertEquals("PREORDERED", initial.path("status").asString());
        assertEquals(json.readTree("[\"SHIPPED\",\"RECEIVED\"]"), initial.path("quickTargets"));

        var shipped = quickUpdate(id, "PREORDERED", "SHIPPED");
        assertTrue(shipped.path("errors").isEmpty());
        assertEquals("SHIPPED", shipped.at("/preorder/status").asString());
        assertEquals(json.readTree("[\"RECEIVED\"]"), shipped.at("/preorder/quickTargets"));

        var stale = quickUpdate(id, "PREORDERED", "RECEIVED");
        assertTrue(stale.path("preorder").isNull());
        assertEquals(json.readTree("""
                [{"field":"status","code":"CONFLICT"}]
                """), stale.path("errors"));
        assertEquals("SHIPPED", query("{ preorder(id: \"" + id + "\") { status } }")
                .at("/preorder/status").asString());

        var invalid = quickUpdate(id, "SHIPPED", "CANCELLED");
        assertEquals(json.readTree("""
                [{"field":"status","code":"INVALID_TRANSITION"}]
                """), invalid.path("errors"));
        var received = quickUpdate(id, "SHIPPED", "RECEIVED");
        assertTrue(received.path("errors").isEmpty());
        assertEquals("RECEIVED", received.at("/preorder/status").asString());
        assertEquals(json.readTree("[]"), received.at("/preorder/quickTargets"));
        assertEquals("15.99", received.at("/preorder/price").asString());
        assertEquals("INVALID_TRANSITION", quickUpdate(id, "RECEIVED", "SHIPPED").at("/errors/0/code").asString());

        String directId = create("{album: \"Arrived directly\"}").asString();
        assertEquals("RECEIVED", quickUpdate(directId, "PREORDERED", "RECEIVED").at("/preorder/status").asString());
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
        var result = query("mutation { createPreorder(input: " + input
                + ") { preorder { id } errors { field code } } }").path("createPreorder");
        assertTrue(result.path("errors").isEmpty(), result::toString);
        return result.at("/preorder/id");
    }

    private JsonNode query(String document) {
        var result = graphQL.execute(document);
        assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
        return json.valueToTree(result.getData());
    }
}
