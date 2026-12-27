package net.einself.presswerk.http;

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
        // Arrange
        start();
        for (String path : new String[]{"/", "/preorders", "/preorders/42/edit", "/assets/test.js"}) {
            // Act
            HttpResponse<String> response = get(path);

            // Assert
            assertEquals(404, response.statusCode(), path);
        }
    }

    @Test
    void returnsClientConfigWithoutSettingCookies() throws Exception {
        // Arrange
        start();

        // Act
        HttpResponse<String> bootstrap = send(graphql("/graphql", """
                { clientConfig { preferredLanguages currency } }
                """));
        HttpResponse<String> oldConfig = get("/client-config");
        HttpResponse<String> oldLocale = send(request("/locale").header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("locale=en")));

        // Assert
        assertEquals(200, bootstrap.statusCode(), bootstrap::body);
        assertTrue(bootstrap.headers().allValues("Set-Cookie").isEmpty());
        assertEquals(json.readTree("""
                {"data":{"clientConfig":{"preferredLanguages":["en"],"currency":"EUR"}}}
                """), json.readTree(bootstrap.body()));
        assertEquals(404, oldConfig.statusCode());
        assertEquals(404, oldLocale.statusCode());
    }

    @Test
    void acceptsGraphQLReadsAndWritesWithoutCookiesOrTokens() throws Exception {
        // Arrange
        start();
        String query = "{ preorders { album } }";

        // Act
        HttpResponse<String> write = send(graphql("/graphql", """
                mutation { createPreorder(input: {album: "New album"}) { preorder { album } } }
                """).header("Origin", server.getURI().toString()).header("Sec-Fetch-Site", "same-origin"));
        HttpResponse<String> read = send(graphql("/graphql", query));
        HttpResponse<String> oldEndpoint = send(graphql("/api/graphql", query));

        // Assert
        assertEquals(200, write.statusCode(), write::body);
        assertTrue(write.headers().allValues("Set-Cookie").isEmpty());
        assertEquals("New album", json.readTree(write.body()).at("/data/createPreorder/preorder/album").asString());
        assertEquals(200, read.statusCode(), read::body);
        assertEquals("New album", json.readTree(read.body()).at("/data/preorders/0/album").asString());
        assertEquals(404, oldEndpoint.statusCode());
    }

    @Test
    void usesConfiguredPublicOriginForHttpRequestsBehindHttpsProxy() throws Exception {
        // Arrange
        String publicOrigin = "https://presswerk.example.test";
        start(publicOrigin);
        String query = "{ preorders { id } }";

        // Act
        HttpResponse<String> accepted = send(graphql("/graphql", query)
                .header("Origin", publicOrigin).header("Sec-Fetch-Site", "same-origin"));
        HttpResponse<String> internalOrigin = send(graphql("/graphql", query)
                .header("Origin", server.getURI().toString()).header("Sec-Fetch-Site", "same-origin"));
        HttpResponse<String> crossSite = send(graphql("/graphql", query)
                .header("Origin", publicOrigin).header("Sec-Fetch-Site", "cross-site"));

        // Assert
        assertEquals("http", server.getURI().getScheme());
        assertEquals(200, accepted.statusCode(), accepted::body);
        assertEquals(json.readTree("{\"data\":{\"preorders\":[]}}"), json.readTree(accepted.body()));
        assertEquals(403, internalOrigin.statusCode());
        assertEquals(403, crossSite.statusCode());
    }

    @Test
    void requiresJsonPostForGraphQL() throws Exception {
        // Arrange
        start();

        // Act
        HttpResponse<String> get = get("/graphql");
        HttpResponse<String> textPost = send(request("/graphql").header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("{\"query\":\"{ preorders { id } }\"}")));

        // Assert
        assertEquals(405, get.statusCode());
        assertEquals("POST", get.headers().firstValue("Allow").orElseThrow());
        assertEquals(415, textPost.statusCode());
    }

    @Test
    void rejectsCrossOriginWrites() throws Exception {
        // Arrange
        start();
        String mutation = "mutation { createPreorder(input: {album: \"Blocked\"}) { preorder { id } } }";

        for (String site : new String[]{"cross-site", "same-site"}) {
            // Act
            HttpResponse<String> response = send(graphql("/graphql", mutation).header("Sec-Fetch-Site", site));

            // Assert
            assertEquals(403, response.statusCode(), site);
        }
        for (String origin : new String[]{"http://127.0.0.1:1", "null"}) {
            // Act
            HttpResponse<String> response = send(graphql("/graphql", mutation).header("Origin", origin));

            // Assert
            assertEquals(403, response.statusCode(), origin);
        }

        // Act
        HttpResponse<String> read = send(graphql("/graphql", "{ preorders { id } }"));

        // Assert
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
