package presswerk;

import io.micronaut.context.ApplicationContext;
import io.micronaut.runtime.server.EmbeddedServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientHttpTest {
    @TempDir Path temp;
    private EmbeddedServer server;
    private HttpClient client;

    @BeforeEach
    void start() {
        server = ApplicationContext.run(EmbeddedServer.class, Map.of(
                "micronaut.server.port", -1, "presswerk.database-path", temp.resolve("client.db").toString(),
                "presswerk.default-locale", "de", "presswerk.currency", "USD"));
        client = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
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
    void bootstrapsAndSwitchesLanguageWithoutLosingFilters() throws Exception {
        var json = new ObjectMapper();
        var bootstrap = get("/client-config");
        assertEquals(200, bootstrap.statusCode());
        assertEquals("no-store", bootstrap.headers().firstValue("Cache-Control").orElseThrow());
        assertTrue(bootstrap.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));
        var config = json.readTree(bootstrap.body());
        assertEquals("de", config.path("language").asString());
        assertEquals("USD", config.path("currency").asString());
        assertEquals("/graphql", config.path("graphqlPath").asString());
        String token = config.path("csrfToken").asString();
        String path = "/preorders?q=Artist%20Name&status=shipped&sort=artist";
        assertEquals(403, switchLanguage("wrong", path).statusCode());
        assertEquals("de", json.readTree(get("/client-config").body()).path("language").asString());
        var change = switchLanguage(token, path);
        assertEquals(303, change.statusCode());
        assertEquals(path, change.headers().firstValue("location").orElseThrow());
        var updated = json.readTree(get("/client-config").body());
        assertEquals("en", updated.path("language").asString());
        assertEquals(token, updated.path("csrfToken").asString());
        assertEquals("/", switchLanguage(token, "///preorders").headers().firstValue("location").orElseThrow());
        var jsonChange = switchLanguageJson(token);
        assertEquals(204, jsonChange.statusCode());
        assertEquals("de", json.readTree(get("/client-config").body()).path("language").asString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(server.getURI().resolve(path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> switchLanguageJson(String token) throws Exception {
        String body = "_csrf=" + URLEncoder.encode(token, StandardCharsets.UTF_8) + "&locale=de";
        var request = HttpRequest.newBuilder(server.getURI().resolve("/locale"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> switchLanguage(String token, String path) throws Exception {
        String body = "_csrf=" + URLEncoder.encode(token, StandardCharsets.UTF_8)
                + "&locale=en&return_to=" + URLEncoder.encode(path, StandardCharsets.UTF_8);
        var request = HttpRequest.newBuilder(server.getURI().resolve("/locale"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
