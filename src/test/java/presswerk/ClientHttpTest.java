package presswerk;

import io.micronaut.context.ApplicationContext;
import io.micronaut.runtime.server.EmbeddedServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientHttpTest {
    @TempDir Path temp;
    private final ObjectMapper json = new ObjectMapper();
    private EmbeddedServer server;
    private HttpClient client;

    @BeforeEach
    void start() {
        server = ApplicationContext.run(EmbeddedServer.class, Map.of(
                "micronaut.server.port", -1, "presswerk.database-path", temp.resolve("client.db").toString(),
                "graphql.path", "/api/graphql", "presswerk.default-locale", "de", "presswerk.currency", "USD"));
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void stop() {
        if (client != null) {
            client.close();
        }
        if (server != null) {
            server.close();
        }
    }

    @Test
    void doesNotServeFrontendRoutes() throws Exception {
        for (String path : new String[]{"/", "/preorders", "/preorders/42/edit", "/assets/test.js"}) {
            assertEquals(404, get(path).statusCode(), path);
        }
    }

    @Test
    void servesInstallationSettingsWithoutSettingCookies() throws Exception {
        var bootstrap = get("/client-config");
        assertEquals(200, bootstrap.statusCode());
        assertEquals("no-store", bootstrap.headers().firstValue("Cache-Control").orElseThrow());
        assertTrue(bootstrap.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));
        assertTrue(bootstrap.headers().allValues("Set-Cookie").isEmpty());
        assertEquals(json.readTree("""
                {"language":"de","currency":"USD"}
                """), json.readTree(bootstrap.body()));
        assertEquals(404, send(request("/locale").header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("locale=en"))).statusCode());
    }

    @Test
    void acceptsGraphQLReadsAndWritesWithoutCookiesOrTokens() throws Exception {
        var write = send(graphql("/graphql", """
                mutation { createPreorder(input: {album: "New album"}) { preorder { album } } }
                """).header("Origin", server.getURI().toString()).header("Sec-Fetch-Site", "same-origin"));
        assertEquals(200, write.statusCode(), write::body);
        assertTrue(write.headers().allValues("Set-Cookie").isEmpty());
        assertEquals("New album", json.readTree(write.body()).at("/data/createPreorder/preorder/album").asString());

        String query = "{ preorders { album } }";
        var read = send(graphql("/graphql", query));
        assertEquals(200, read.statusCode(), read::body);
        assertEquals("New album", json.readTree(read.body()).at("/data/preorders/0/album").asString());
        assertEquals(404, send(graphql("/api/graphql", query)).statusCode());
    }

    @Test
    void requiresJsonPostForGraphQL() throws Exception {
        var get = get("/graphql");
        assertEquals(405, get.statusCode());
        assertEquals("POST", get.headers().firstValue("Allow").orElseThrow());
        assertEquals(415, send(request("/graphql").header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("{\"query\":\"{ preorders { id } }\"}"))).statusCode());
    }

    @Test
    void rejectsCrossOriginWrites() throws Exception {
        String mutation = "mutation { createPreorder(input: {album: \"Blocked\"}) { preorder { id } } }";
        for (String site : new String[]{"cross-site", "same-site"}) {
            assertEquals(403, send(graphql("/graphql", mutation).header("Sec-Fetch-Site", site)).statusCode(), site);
        }
        for (String origin : new String[]{"http://127.0.0.1:1", "null"}) {
            assertEquals(403, send(graphql("/graphql", mutation).header("Origin", origin)).statusCode(), origin);
        }
        var read = send(graphql("/graphql", "{ preorders { id } }"));
        assertEquals(200, read.statusCode(), read::body);
        assertEquals(json.readTree("{\"data\":{\"preorders\":[]}}"), json.readTree(read.body()));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(request(path).GET());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(server.getURI().resolve(path));
    }

    private HttpRequest.Builder graphql(String path, String query) {
        return request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("query", query))));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
