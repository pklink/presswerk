package net.einself.presswerk.preorder;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.exceptions.BeanInstantiationException;
import io.micronaut.runtime.server.EmbeddedServer;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.port.in.PreorderQueries;
import org.junit.jupiter.api.Tag;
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

import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.document;
import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.response;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Tag("integration")
class MigrationTest {
    @TempDir Path temp;
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void roundTripsPhoenixRecordsThroughGraphQL() throws Exception {
        // Arrange
        Path db = phoenixFixture();
        String oldId = "41";
        String newId;

        // Act
        String operations = document("MigrationTest/roundTripsPhoenixRecordsThroughGraphQL/act");
        try (EmbeddedServer server = start(db); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode old = execute(client, server, operations, "LegacyPreorder", Map.of("id", oldId))
                    .path("preorder");

            // Assert
            assertThatJson(old).isEqualTo(response("MigrationTest/roundTripsPhoenixRecordsThroughGraphQL/assert"));

            // Act
            update(client, server, operations, oldId);
            newId = insert(client, server, operations, "existing album").path("id").asString();

            // Assert
            assertTrue(Long.parseLong(newId) > 41);
        }
        // Act
        try (EmbeddedServer server = start(db); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode records = readPersisted(client, server, operations, oldId, newId);
            Preorder existing = server.getApplicationContext().getBean(PreorderQueries.class).get(41);

            // Assert
            assertPersisted(records, newId);
            assertEquals(LocalDate.of(2026, 10, 2), existing.orderedAt());
            assertEquals(Instant.parse("2026-10-02T13:14:15Z"), existing.insertedAt());
            assertEquals("19.99", existing.price().toPlainString());
            assertNull(existing.releaseDate());
        }
    }

    @Test
    void rejectsDuplicatesOfMigratedPhoenixRecords() throws Exception {
        // Arrange
        Path db = phoenixFixture();
        try (EmbeddedServer server = start(db); HttpClient client = HttpClient.newHttpClient()) {
            // Act
            String operations = document("MigrationTest/rejectsDuplicatesOfMigratedPhoenixRecords/act");
            JsonNode duplicate = execute(client, server, operations, "CreatePreorder",
                    Map.of("input", Map.of("artist", " ", "album", "Existing album")));

            // Assert
            assertThatJson(duplicate).node("createPreorder.errors[0].code").isStringEqualTo("DUPLICATE");
        }
    }

    @Test
    void initializesFreshDatabase() throws Exception {
        // Arrange
        Path db = temp.resolve("new.db");

        // Act
        String operations = document("MigrationTest/initializesFreshDatabase/act");
        try (EmbeddedServer server = start(db); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode inserted = insert(client, server, operations, "New installation");

            // Assert
            assertThatJson(inserted).node("id").isStringEqualTo("1");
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
        String operations = document("MigrationTest/roundTripsCopyOfExistingPhoenixDatabase/act");
        try (EmbeddedServer server = start(copy); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode existing = execute(client, server, operations, "PreorderAlbum", Map.of("id", existingId));
            update(client, server, operations, existingId);
            newId = insert(client, server, operations, "Phoenix compatibility check " + temp.getFileName())
                    .path("id").asString();

            // Assert
            assertThatJson(existing).node("preorder.id").isStringEqualTo(existingId);
        }

        // Act
        try (EmbeddedServer server = start(copy); HttpClient client = HttpClient.newHttpClient()) {
            JsonNode records = readPersisted(client, server, operations, existingId, newId);

            // Assert
            assertPersisted(records, newId);
        }
    }

    private Path phoenixFixture() throws Exception {
        Path db = temp.resolve("phoenix.db");
        try (InputStream fixture = getClass().getResourceAsStream("/phoenix-preorders.sql");
             Connection connection = DriverManager.getConnection("jdbc:sqlite:" + db);
             Statement sql = connection.createStatement()) {
            for (String ddl : new String(fixture.readAllBytes(), StandardCharsets.UTF_8).split(";\\s*")) {
                sql.executeUpdate(ddl);
            }
        }
        return db;
    }

    private EmbeddedServer start(Path db) {
        return ApplicationContext.run(EmbeddedServer.class,
                Map.of("micronaut.server.port", -1, "presswerk.database-path", db.toString()));
    }

    private void update(HttpClient client, EmbeddedServer server, String operations, String id) throws Exception {
        String version = execute(client, server, operations, "PreorderVersion", Map.of("id", id))
                .at("/preorder/version").asString();
        JsonNode result = execute(client, server, operations, "UpdatePreorder",
                Map.of("id", id, "version", version, "input", Map.of("status", "received", "price", "19.99")));
        assertThatJson(result).node("updatePreorder.preorder.id").isStringEqualTo(id);
    }

    private JsonNode insert(HttpClient client, EmbeddedServer server, String operations, String album) throws Exception {
        return execute(client, server, operations, "CreatePreorder",
                Map.of("input", Map.of("album", album, "releaseDate", "2027-01-02", "price", "999999999.99")))
                .at("/createPreorder/preorder");
    }

    private JsonNode readPersisted(HttpClient client, EmbeddedServer server, String operations, String oldId, String newId)
            throws Exception {
        return execute(client, server, operations, "PersistedPreorders", Map.of("oldId", oldId, "newId", newId));
    }

    private void assertPersisted(JsonNode records, String newId) {
        assertThatJson(records).node("edited.status").isStringEqualTo("RECEIVED");
        assertThatJson(records).node("edited.price").isStringEqualTo("19.99");
        JsonNode inserted = records.path("added");
        assertThatJson(inserted).node("id").isStringEqualTo(newId);
        assertThatJson(inserted).node("artist").isNull();
        assertThatJson(inserted).node("orderedAt").isNull();
        assertThatJson(inserted).node("status").isStringEqualTo("PREORDERED");
        assertThatJson(inserted).node("releaseDate").isStringEqualTo("2027-01-02");
        assertThatJson(inserted).node("price").isStringEqualTo("999999999.99");
        Instant createdAt = Instant.parse(inserted.path("insertedAt").asString());
        assertEquals(createdAt, Instant.parse(inserted.path("updatedAt").asString()));
    }

    private JsonNode execute(HttpClient client, EmbeddedServer server, String document,
                             String operation, Map<String, Object> variables) throws Exception {
        URI endpoint = server.getURI().resolve("/graphql");
        String body = json.writeValueAsString(Map.of("query", document, "operationName", operation, "variables", variables));
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response::body);
        JsonNode payload = json.readTree(response.body());
        assertThatJson(payload).node("errors").isAbsent();
        return payload.path("data");
    }
}
