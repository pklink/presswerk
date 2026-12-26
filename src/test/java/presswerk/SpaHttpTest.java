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
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpaHttpTest {
    @TempDir Path temp;
    private EmbeddedServer server;
    private HttpClient client;

    @BeforeEach
    void start() throws Exception {
        server = ApplicationContext.run(EmbeddedServer.class, Map.of(
                "micronaut.server.port", -1, "presswerk.database-path", temp.resolve("spa.db").toString(),
                "presswerk.frontend-dist-directory", Path.of(getClass().getResource("/test-spa").toURI()).toString(),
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
    void servesTheSpaOnlyOnKnownNavigationRoutesAndServesItsAssets() throws Exception {
        var entry = get("/");
        assertEquals(200, entry.statusCode());
        assertEquals("no-cache", entry.headers().firstValue("Cache-Control").orElseThrow());
        assertTrue(entry.headers().firstValue("Content-Type").orElseThrow().startsWith("text/html"));
        assertTrue(entry.body().contains("<div id=\"app\"></div>"));
        for (String path : new String[]{"/preorders", "/preorders?q=Artist%20Name&sort=artist", "/preorders/42",
                "/preorders/-1", "/preorders/new", "/preorders/42/edit", "/preorders/42/delete"}) {
            var deepLink = get(path);
            assertEquals(200, deepLink.statusCode(), path);
            assertEquals(entry.body(), deepLink.body(), path);
        }

        assertBundle(entry.body(), "src", "js", "javascript");
        assertBundle(entry.body(), "href", "css", "text/css");
        for (String path : new String[]{"/unknown", "/app", "/preorders/new/edit", "/preorders/42/status",
                "/assets/missing.js", "/assets/app.js", "/assets/app.css"}) {
            assertEquals(404, get(path).statusCode(), path);
        }
        assertEquals(405, get("/graphql").statusCode());
        var oldForm = client.send(HttpRequest.newBuilder(server.getURI().resolve("/preorders"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("album=Removed")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(405, oldForm.statusCode());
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

    private void assertBundle(String html, String attribute, String extension, String contentType) throws Exception {
        var asset = Pattern.compile(attribute + "=\"(/assets/[^\"\\s]+\\." + extension + ")\"").matcher(html);
        assertTrue(asset.find(), html);
        var response = get(asset.group(1));
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().contains(contentType));
        assertFalse(response.body().isBlank());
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
