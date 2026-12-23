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
    void listsAndGroupsPreordersLikePhoenix() {
        create("{artist: \"Zebra\", album: \"First\", releaseDate: \"2025-01-03\"}");
        create("{artist: \"a Band\", album: \"100%_ Hits\", releaseDate: \"2025-01-02\", status: SHIPPED}");
        create("{artist: \"B Band\", album: \"100xx Hits\"}");
        create("{artist: \"C Band\", album: \"Done\", releaseDate: \"2025-02-01\", status: RECEIVED}");
        create("{artist: \"D Band\", album: \"Gone\", releaseDate: \"2025-02-02\", status: CANCELLED}");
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

    private JsonNode create(String input) {
        return query("mutation { createPreorder(input: " + input + ") { id } }").path("createPreorder");
    }

    private JsonNode query(String document) {
        var result = graphQL.execute(document);
        assertTrue(result.getErrors().isEmpty(), () -> result.getErrors().toString());
        return json.valueToTree(result.getData());
    }
}
