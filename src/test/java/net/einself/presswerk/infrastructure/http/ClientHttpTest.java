package net.einself.presswerk.infrastructure.http;

import io.micronaut.context.ApplicationContext;
import io.micronaut.runtime.server.EmbeddedServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.Map;

import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.document;
import static net.einself.presswerk.infrastructure.graphql.GraphQLFixtures.response;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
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
        String query = document("ClientHttpTest/returnsClientConfigWithoutSettingCookies/act");
        HttpResponse<String> bootstrap = send(graphql("/graphql", query));

        // Assert
        assertEquals(200, bootstrap.statusCode(), bootstrap::body);
        assertTrue(bootstrap.headers().allValues("Set-Cookie").isEmpty());
        assertThatJson(bootstrap.body()).isEqualTo(response("ClientHttpTest/returnsClientConfigWithoutSettingCookies/assert"));
    }

    @Test
    void acceptsGraphQLReadsAndWritesWithoutCookiesOrTokens() throws Exception {
        // Arrange
        start();

        // Act
        String mutation = document("ClientHttpTest/acceptsGraphQLReadsAndWritesWithoutCookiesOrTokens/act-create-preorder");
        String query = document("ClientHttpTest/acceptsGraphQLReadsAndWritesWithoutCookiesOrTokens/act-list-preorders");
        HttpResponse<String> write = send(createPreorder(mutation, "New album")
                .header("Origin", server.getURI().toString()).header("Sec-Fetch-Site", "same-origin"));
        HttpResponse<String> read = send(graphql("/graphql", query));

        // Assert
        assertEquals(200, write.statusCode(), write::body);
        assertTrue(write.headers().allValues("Set-Cookie").isEmpty());
        assertThatJson(write.body()).node("data.createPreorder.preorder.album").isStringEqualTo("New album");
        assertEquals(200, read.statusCode(), read::body);
        assertThatJson(read.body()).node("data.preorders[0].album").isStringEqualTo("New album");
    }

    @Test
    void doesNotServeRemovedEndpoints() throws Exception {
        // Arrange
        start();

        // Act
        String query = document("ClientHttpTest/doesNotServeRemovedEndpoints/act");
        HttpResponse<String> oldConfig = get("/client-config");
        HttpResponse<String> oldLocale = send(request("/locale").header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("locale=en")));
        HttpResponse<String> oldGraphql = send(graphql("/api/graphql", query));

        // Assert
        assertEquals(404, oldConfig.statusCode());
        assertEquals(404, oldLocale.statusCode());
        assertEquals(404, oldGraphql.statusCode());
    }

    @Test
    void usesConfiguredPublicOriginForHttpRequestsBehindHttpsProxy() throws Exception {
        // Arrange
        String publicOrigin = "https://presswerk.example.test";
        start(publicOrigin);

        // Act
        String query = document("ClientHttpTest/usesConfiguredPublicOriginForHttpRequestsBehindHttpsProxy/act");
        HttpResponse<String> accepted = send(graphql("/graphql", query)
                .header("Origin", publicOrigin).header("Sec-Fetch-Site", "same-origin"));
        HttpResponse<String> internalOrigin = send(graphql("/graphql", query)
                .header("Origin", server.getURI().toString()).header("Sec-Fetch-Site", "same-origin"));
        HttpResponse<String> crossSite = send(graphql("/graphql", query)
                .header("Origin", publicOrigin).header("Sec-Fetch-Site", "cross-site"));

        // Assert
        assertEquals("http", server.getURI().getScheme());
        assertEquals(200, accepted.statusCode(), accepted::body);
        assertThatJson(accepted.body())
                .isEqualTo(response("ClientHttpTest/usesConfiguredPublicOriginForHttpRequestsBehindHttpsProxy/assert"));
        assertEquals(403, internalOrigin.statusCode());
        assertEquals(403, crossSite.statusCode());
    }

    @Test
    void requiresPostForGraphQL() throws Exception {
        // Arrange
        start();

        // Act
        HttpResponse<String> get = get("/graphql");

        // Assert
        assertEquals(405, get.statusCode());
        assertEquals("POST", get.headers().firstValue("Allow").orElseThrow());
    }

    @Test
    void requiresJsonForGraphQLPosts() throws Exception {
        // Arrange
        start();

        // Act
        String query = document("ClientHttpTest/requiresJsonForGraphQLPosts/act");
        HttpResponse<String> textPost = send(request("/graphql").header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("query", query)))));

        // Assert
        assertEquals(415, textPost.statusCode());
    }

    @Test
    void rejectsCrossOriginWrites() throws Exception {
        // Arrange
        start();

        // Act
        String mutation = document("ClientHttpTest/rejectsCrossOriginWrites/act-create-preorder");

        for (String site : new String[]{"cross-site", "same-site"}) {
            // Act
            HttpResponse<String> response = send(createPreorder(mutation, "Blocked").header("Sec-Fetch-Site", site));

            // Assert
            assertEquals(403, response.statusCode(), site);
        }
        for (String origin : new String[]{"http://127.0.0.1:1", "null"}) {
            // Act
            HttpResponse<String> response = send(createPreorder(mutation, "Blocked").header("Origin", origin));

            // Assert
            assertEquals(403, response.statusCode(), origin);
        }

        // Act
        String query = document("ClientHttpTest/rejectsCrossOriginWrites/act-list-preorders");
        HttpResponse<String> read = send(graphql("/graphql", query));

        // Assert
        assertEquals(200, read.statusCode(), read::body);
        assertThatJson(read.body()).isEqualTo(response("ClientHttpTest/rejectsCrossOriginWrites/assert"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(request(path).GET());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(server.getURI().resolve(path));
    }

    private HttpRequest.Builder graphql(String path, String query) {
        return graphql(path, Map.of("query", query));
    }

    private HttpRequest.Builder createPreorder(String mutation, String album) {
        return graphql("/graphql", Map.of("query", mutation, "variables", Map.of("album", album)));
    }

    private HttpRequest.Builder graphql(String path, Map<String, Object> body) {
        return request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
