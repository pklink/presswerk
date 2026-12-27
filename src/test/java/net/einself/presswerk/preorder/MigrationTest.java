package net.einself.presswerk.preorder;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.exceptions.BeanInstantiationException;
import io.micronaut.runtime.server.EmbeddedServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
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
        // Arrange
        Path db = temp.resolve("phoenix.db");
        try (InputStream fixture = getClass().getResourceAsStream("/phoenix-preorders.sql");
             Connection connection = DriverManager.getConnection("jdbc:sqlite:" + db);
             Statement sql = connection.createStatement()) {
            for (String ddl : new String(fixture.readAllBytes(), StandardCharsets.UTF_8).split(";\\s*")) {
                sql.executeUpdate(ddl);
            }
        }

        String oldId = "41";
        String newId;

        // Act
        try (EmbeddedServer server = start(db); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode old = query(client, server, """
                    { preorder(id: "41") {
                        id artist album shop orderedAt releaseDate status coverUrl articleUrl orderUrl
                        notes insertedAt updatedAt price
                    } }
                """).path("preorder");

            // Assert
            assertEquals(json.readTree("""
                    {"id":"41","artist":null,"album":"Existing album","shop":null,"orderedAt":"2026-10-02",
                     "releaseDate":null,"status":"SHIPPED","coverUrl":null,"articleUrl":null,"orderUrl":null,
                     "notes":"First pressing","insertedAt":"2026-10-02T13:14:15Z",
                     "updatedAt":"2026-10-03T14:15:16Z","price":"12.3"}
                    """), old);

            // Act
            update(client, server, oldId);
            newId = insert(client, server, "existing album").path("id").asString();
            JsonNode duplicate = query(client, server, """
                    mutation { createPreorder(input: { artist: " ", album: "Existing album" }) { errors { code } } }
                    """);

            // Assert
            assertTrue(Long.parseLong(newId) > 41);
            assertEquals("DUPLICATE", duplicate.at("/createPreorder/errors/0/code").asString());
        }
        // Act
        try (EmbeddedServer server = start(db); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode records = readPersisted(client, server, oldId, newId);
            PreorderRepository repository = server.getApplicationContext().getBean(PreorderRepository.class);
            Preorder existing = repository.find(41);

            // Assert
            assertPersisted(records, newId);
            assertEquals(LocalDate.of(2026, 10, 2), existing.orderedAt());
            assertEquals(Instant.parse("2026-10-02T13:14:15Z"), existing.insertedAt());
            assertEquals("19.99", existing.price().toPlainString());
            assertNull(existing.releaseDate());
        }
    }

    @Test
    void initializesFreshDatabase() throws Exception {
        // Arrange
        Path db = temp.resolve("new.db");

        // Act
        try (EmbeddedServer server = start(db); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode inserted = insert(client, server, "New installation");

            // Assert
            assertEquals("1", inserted.path("id").asString());
        }
    }

    @Test
    void rejectsOlderSchemaWithoutChangingIt() throws Exception {
        // Arrange
        Path db = temp.resolve("old.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + db);
             Statement sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TABLE preorders (id INTEGER PRIMARY KEY, album TEXT NOT NULL)");

            // Act
            BeanInstantiationException error = assertThrows(BeanInstantiationException.class, () -> start(db));

            // Assert
            assertTrue(error.getMessage().contains("Incompatible Presswerk schema or migration history"));
            try (ResultSet columns = sql.executeQuery("SELECT count(*) FROM pragma_table_info('preorders')")) {
                assertTrue(columns.next());
                assertEquals(2, columns.getInt(1));
            }
        }
    }

    @Test
    void roundTripsCopyOfExistingPhoenixDatabase() throws Exception {
        // Arrange
        String source = System.getProperty("presswerk.phoenixDb");
        assumeTrue(source != null, "Run with -PphoenixDb=/path/to/presswerk.db to check an existing database");
        Path copy = temp.resolve("copy.db");
        String existingId;
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + Path.of(source).toUri() + "?mode=ro");
             PreparedStatement snapshot = connection.prepareStatement("VACUUM INTO ?");
             Statement sql = connection.createStatement()) {
            snapshot.setString(1, copy.toString());
            snapshot.executeUpdate();
            try (ResultSet row = sql.executeQuery("SELECT id FROM preorders ORDER BY id LIMIT 1")) {
                assertTrue(row.next(), "Use a Phoenix database containing at least one preorder");
                existingId = row.getString(1);
            }
        }
        String newId;

        // Act
        try (EmbeddedServer server = start(copy); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode existing = query(client, server, "{ preorder(id: \"" + existingId + "\") { id album } }");
            update(client, server, existingId);
            newId = insert(client, server, "Phoenix compatibility check " + temp.getFileName()).path("id").asString();

            // Assert
            assertEquals(existingId, existing.path("preorder").path("id").asString());
        }

        // Act
        try (EmbeddedServer server = start(copy); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode records = readPersisted(client, server, existingId, newId);

            // Assert
            assertPersisted(records, newId);
        }
    }

    private EmbeddedServer start(Path db) {
        return ApplicationContext.run(EmbeddedServer.class,
                Map.of("micronaut.server.port", -1, "presswerk.database-path", db.toString()));
    }

    private void update(HttpClient client, EmbeddedServer server, String id) throws Exception {
        String version = query(client, server, "{ preorder(id: \"" + id + "\") { version } }")
                .at("/preorder/version").asString();
        JsonNode result = query(client, server, """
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

    private JsonNode readPersisted(HttpClient client, EmbeddedServer server, String oldId, String newId) throws Exception {
        return query(client, server, """
                {
                  edited: preorder(id: "%s") { status price }
                  added: preorder(id: "%s") { id artist orderedAt status releaseDate price insertedAt updatedAt }
                }
                """.formatted(oldId, newId));
    }

    private void assertPersisted(JsonNode records, String newId) {
        assertEquals("RECEIVED", records.path("edited").path("status").asString());
        assertEquals("19.99", records.path("edited").path("price").asString());
        JsonNode inserted = records.path("added");
        assertEquals(newId, inserted.path("id").asString());
        assertTrue(inserted.path("artist").isNull());
        assertTrue(inserted.path("orderedAt").isNull());
        assertEquals("PREORDERED", inserted.path("status").asString());
        assertEquals("2027-01-02", inserted.path("releaseDate").asString());
        assertEquals("999999999.99", inserted.path("price").asString());
        Instant createdAt = Instant.parse(inserted.path("insertedAt").asString());
        assertEquals(createdAt, Instant.parse(inserted.path("updatedAt").asString()));
    }

    private JsonNode query(HttpClient client, EmbeddedServer server, String query) throws Exception {
        URI endpoint = server.getURI().resolve("/graphql");
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("query", query)))).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response::body);
        JsonNode payload = json.readTree(response.body());
        assertFalse(payload.has("errors"), payload::toString);
        return payload.path("data");
    }
}
