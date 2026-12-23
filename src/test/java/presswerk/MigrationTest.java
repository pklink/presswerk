package presswerk;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.exceptions.BeanInstantiationException;
import io.micronaut.runtime.server.EmbeddedServer;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class MigrationTest {
    @TempDir Path temp;
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void roundTripsPhoenixRecordsThroughGraphQL() throws Exception {
        Path db = temp.resolve("phoenix.db");
        try (var fixture = getClass().getResourceAsStream("/phoenix-preorders.sql");
             var connection = DriverManager.getConnection("jdbc:sqlite:" + db);
             var sql = connection.createStatement()) {
            for (String ddl : new String(fixture.readAllBytes(), StandardCharsets.UTF_8).split(";\\s*")) {
                sql.executeUpdate(ddl);
            }
        }

        String oldId = "41";
        String newId;
        try (var server = start(db); var client = browser()) {
            JsonNode old = query(client, server, """
                    { preorder(id: "41") {
                        id artist album shop orderedAt releaseDate status coverUrl articleUrl orderUrl
                        notes insertedAt updatedAt price
                    } }
                    """).path("preorder");
            assertEquals(json.readTree("""
                    {"id":"41","artist":null,"album":"Existing album","shop":null,"orderedAt":"2026-10-02",
                     "releaseDate":null,"status":"SHIPPED","coverUrl":null,"articleUrl":null,"orderUrl":null,
                     "notes":"First pressing","insertedAt":"2026-10-02T13:14:15Z",
                     "updatedAt":"2026-10-03T14:15:16Z","price":"12.3"}
                    """), old);

            update(client, server, oldId);
            newId = insert(client, server, "existing album").path("id").asString();
            assertTrue(Long.parseLong(newId) > 41);
            JsonNode duplicate = query(client, server, """
                    mutation { createPreorder(input: { artist: " ", album: "Existing album" }) { errors { code } } }
                    """);
            assertEquals("DUPLICATE", duplicate.at("/createPreorder/errors/0/code").asString());
        }
        try (var server = start(db); var client = browser()) {
            assertPersisted(client, server, oldId, newId);
            var repository = server.getApplicationContext().getBean(PreorderRepository.class);
            Preorder existing = repository.find(41);
            assertEquals(LocalDate.of(2026, 10, 2), existing.orderedAt());
            assertEquals(Instant.parse("2026-10-02T13:14:15Z"), existing.insertedAt());
            assertEquals("19.99", existing.price().toPlainString());
            assertNull(existing.releaseDate());
        }
    }

    @Test
    void initializesFreshDatabaseAndServesPackagedAssets() throws Exception {
        try (var server = start(temp.resolve("new.db")); var client = browser()) {
            URI base = server.getURI();
            var page = send(client, HttpRequest.newBuilder(base.resolve("/")).GET().build());
            assertEquals(200, page.statusCode());
            assertTrue(page.body().contains("btn btn-ghost"));
            assertTrue(page.body().contains("hero-chart-bar-micro"));
            var css = send(client, HttpRequest.newBuilder(base.resolve("/assets/app.css")).GET().build());
            assertEquals(200, css.statusCode());
            assertTrue(css.body().contains(".btn{"));
            assertTrue(css.body().contains("--hero-chart-bar-micro:url("));
            assertEquals(200, send(client, HttpRequest.newBuilder(base.resolve("/assets/app.js")).GET().build())
                    .statusCode());
            assertEquals(405, send(client, HttpRequest.newBuilder(base.resolve("/graphql")).GET().build()).statusCode());
            String mutation = "mutation { createPreorder(input: {album: \"Blocked\"}) { preorder { id } } }";
            assertEquals(403, send(client, graphqlRequest(server, mutation).build()).statusCode());
            assertEquals(403, send(client, graphqlRequest(server, mutation)
                    .header("X-CSRF-Token", "wrong").build()).statusCode());
            String token = csrfToken(page);
            assertEquals(403, send(client, graphqlRequest(server, mutation)
                    .header("X-CSRF-Token", token).header("Sec-Fetch-Site", "cross-site").build()).statusCode());
            try (var other = browser()) {
                assertEquals(403, send(other, graphqlRequest(server, mutation)
                        .header("X-CSRF-Token", token).build()).statusCode());
            }
            assertEquals("1", insert(client, server, "New installation").path("id").asString());
        }
    }

    @Test
    void rejectsOlderSchemaWithoutChangingIt() throws Exception {
        Path db = temp.resolve("old.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + db);
             var sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TABLE preorders (id INTEGER PRIMARY KEY, album TEXT NOT NULL)");
            var error = assertThrows(BeanInstantiationException.class, () -> start(db));
            assertTrue(error.getMessage().contains("Incompatible Presswerk schema or migration history"));
            try (var columns = sql.executeQuery("SELECT count(*) FROM pragma_table_info('preorders')")) {
                assertTrue(columns.next());
                assertEquals(2, columns.getInt(1));
            }
        }
    }

    @Test
    void roundTripsCopyOfExistingPhoenixDatabase() throws Exception {
        String source = System.getProperty("presswerk.phoenixDb");
        assumeTrue(source != null, "Run with -PphoenixDb=/path/to/presswerk.db to check an existing database");
        Path copy = temp.resolve("copy.db");
        String existingId;
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + Path.of(source).toUri() + "?mode=ro");
             var snapshot = connection.prepareStatement("VACUUM INTO ?");
             var sql = connection.createStatement()) {
            snapshot.setString(1, copy.toString());
            snapshot.executeUpdate();
            try (var row = sql.executeQuery("SELECT id FROM preorders ORDER BY id LIMIT 1")) {
                assertTrue(row.next(), "Use a Phoenix database containing at least one preorder");
                existingId = row.getString(1);
            }
        }
        String newId;
        try (var server = start(copy); var client = browser()) {
            var existing = query(client, server, "{ preorder(id: \"" + existingId + "\") { id album } }");
            assertEquals(existingId, existing.path("preorder").path("id").asString());
            update(client, server, existingId);
            newId = insert(client, server, "Phase 1 compatibility check " + temp.getFileName()).path("id").asString();
        }
        try (var server = start(copy); var client = browser()) {
            assertPersisted(client, server, existingId, newId);
        }
    }

    private EmbeddedServer start(Path db) {
        return ApplicationContext.run(EmbeddedServer.class,
                Map.of("micronaut.server.port", -1, "presswerk.database-path", db.toString()));
    }

    private void update(HttpClient client, EmbeddedServer server, String id) throws Exception {
        String version = query(client, server, "{ preorder(id: \"" + id + "\") { version } }")
                .at("/preorder/version").asString();
        var result = query(client, server, """
                mutation {
                  updatePreorder(id: "%s", expectedVersion: "%s", input: {status: "received", price: "19.99"}) {
                    preorder { id }
                    errors { field code }
                  }
                }
                """.formatted(id, version));
        assertEquals(id, result.at("/updatePreorder/preorder/id").asString(), result::toString);
    }

    private JsonNode insert(HttpClient client, EmbeddedServer server, String album) throws Exception {
        return query(client, server, """
                mutation {
                  createPreorder(input: { album: %s, releaseDate: "2027-01-02", price: "999999999.99" }) {
                    preorder { id }
                  }
                }
                """.formatted(json.writeValueAsString(album))).at("/createPreorder/preorder");
    }

    private void assertPersisted(HttpClient client, EmbeddedServer server, String oldId, String newId) throws Exception {
        var records = query(client, server, """
                {
                  edited: preorder(id: "%s") { status price }
                  added: preorder(id: "%s") { id artist orderedAt status releaseDate price insertedAt updatedAt }
                }
                """.formatted(oldId, newId));
        assertEquals("RECEIVED", records.path("edited").path("status").asString());
        assertEquals("19.99", records.path("edited").path("price").asString());
        var inserted = records.path("added");
        assertEquals(newId, inserted.path("id").asString());
        assertTrue(inserted.path("artist").isNull());
        assertTrue(inserted.path("orderedAt").isNull());
        assertEquals("PREORDERED", inserted.path("status").asString());
        assertEquals("2027-01-02", inserted.path("releaseDate").asString());
        assertEquals("999999999.99", inserted.path("price").asString());
        var createdAt = Instant.parse(inserted.path("insertedAt").asString());
        assertEquals(createdAt, Instant.parse(inserted.path("updatedAt").asString()));
    }

    private JsonNode query(HttpClient client, EmbeddedServer server, String query) throws Exception {
        var page = send(client, HttpRequest.newBuilder(server.getURI().resolve("/")).GET().build());
        var response = send(client, graphqlRequest(server, query).header("X-CSRF-Token", csrfToken(page)).build());
        assertEquals(200, response.statusCode(), response::body);
        var payload = json.readTree(response.body());
        assertFalse(payload.has("errors"), payload::toString);
        return payload.path("data");
    }

    private HttpRequest.Builder graphqlRequest(EmbeddedServer server, String query) {
        return HttpRequest.newBuilder(server.getURI().resolve("/graphql"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("query", query))));
    }

    private String csrfToken(HttpResponse<String> page) {
        assertEquals(200, page.statusCode(), page::body);
        return Jsoup.parse(page.body()).selectFirst("meta[name=csrf-token]").attr("content");
    }

    private HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    }

    private HttpResponse<String> send(HttpClient client, HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
