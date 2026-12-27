package presswerk;

import io.micronaut.context.ApplicationContext;
import io.micronaut.runtime.server.EmbeddedServer;
import org.junit.jupiter.api.AfterEach;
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

    private void start() {
        start("");
    }

    private void start(String publicOrigin) {
        server = ApplicationContext.run(EmbeddedServer.class, Map.of(
                "micronaut.server.port", -1, "presswerk.database-path", temp.resolve("client.db").toString(),
                "graphql.path", "/api/graphql", "presswerk.public-origin", publicOrigin));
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
        start();
        for (String path : new String[]{"/", "/preorders", "/preorders/42/edit", "/assets/test.js"}) {
            assertEquals(404, get(path).statusCode(), path);
        }
    }

    @Test
    void returnsClientConfigWithoutSettingCookies() throws Exception {
        start();
        var bootstrap = send(graphql("/graphql", """
                { clientConfig { preferredLanguages(default: ["fr"]) currency(default: "EUR") } }
                """));
        assertEquals(200, bootstrap.statusCode(), bootstrap::body);
        assertTrue(bootstrap.headers().allValues("Set-Cookie").isEmpty());
        assertEquals(json.readTree("""
                {"data":{"clientConfig":{"preferredLanguages":["fr"],"currency":"EUR"}}}
                """), json.readTree(bootstrap.body()));
        assertEquals(404, get("/client-config").statusCode());
        assertEquals(404, send(request("/locale").header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("locale=en"))).statusCode());
    }

    @Test
    void acceptsGraphQLReadsAndWritesWithoutCookiesOrTokens() throws Exception {
        start();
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
    void usesConfiguredPublicOriginForHttpRequestsBehindHttpsProxy() throws Exception {
        String publicOrigin = "https://presswerk.example.test";
        start(publicOrigin);
        String query = "{ preorders { id } }";

        assertEquals("http", server.getURI().getScheme());
        var accepted = send(graphql("/graphql", query)
                .header("Origin", publicOrigin).header("Sec-Fetch-Site", "same-origin"));
        assertEquals(200, accepted.statusCode(), accepted::body);
        assertEquals(json.readTree("{\"data\":{\"preorders\":[]}}"), json.readTree(accepted.body()));
        assertEquals(403, send(graphql("/graphql", query)
                .header("Origin", server.getURI().toString()).header("Sec-Fetch-Site", "same-origin")).statusCode());
        assertEquals(403, send(graphql("/graphql", query)
                .header("Origin", publicOrigin).header("Sec-Fetch-Site", "cross-site")).statusCode());
    }

    @Test
    void requiresJsonPostForGraphQL() throws Exception {
        start();
        var get = get("/graphql");
        assertEquals(405, get.statusCode());
        assertEquals("POST", get.headers().firstValue("Allow").orElseThrow());
        assertEquals(415, send(request("/graphql").header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("{\"query\":\"{ preorders { id } }\"}"))).statusCode());
    }

    @Test
    void rejectsCrossOriginWrites() throws Exception {
        start();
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
