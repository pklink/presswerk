package presswerk;

import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.test.support.TestPropertyProvider;
import jakarta.inject.Inject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest(transactional = false)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HtmlPagesTest implements TestPropertyProvider {
    @TempDir static Path temp;
    @Inject EmbeddedServer server;
    @Inject Preorders preorders;

    @Override
    public Map<String, String> getProperties() {
        try {
            Path config = Files.writeString(temp.resolve("settings.json"), """
                    {"default_locale":"de","currency":"USD"}
                    """);
            return Map.of("presswerk.database-path", temp.resolve("html.db").toString(),
                    "presswerk.config-path", config.toString(), "micronaut.server.port", "-1");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void rendersTheDashboardAndPreservesFiltersWhenSwitchingLanguage() throws Exception {
        long id = preorders.create(Map.of("album", "Localized test album", "artist", "Test artist",
                "releaseDate", "2026-10-12", "price", "24.99", "status", "shipped")).preorder().id();
        try (var client = browser()) {
            var dashboard = page(get(client, "/"), 200);
            assertEquals("de", dashboard.selectFirst("html").attr("lang"));
            assertTrue(dashboard.select("#month-2026-10-01 a").text().contains("Localized test album"));

            String filtered = "/preorders?q=Localized%20test&status=shipped&sort=artist";
            var listing = page(get(client, filtered), 200);
            assertTrue(listing.select("#preorder-" + id).text().contains("Versendet"));
            assertEquals("artist", listing.selectFirst("#sort option[selected]").val());
            assertTrue(listing.select("#filter-form input[name=_csrf]").isEmpty());
            var response = submit(client, listing.selectFirst("#locale-form"), Map.of("locale", "en"));
            assertEquals(303, response.statusCode());
            assertEquals(filtered, response.headers().firstValue("location").orElseThrow());

            var english = page(get(client, filtered), 200);
            assertEquals("en", english.selectFirst("html").attr("lang"));
            assertEquals("Localized test", english.selectFirst("#q").val());
            assertEquals("shipped", english.selectFirst("#status-filter option[selected]").val());
            assertTrue(english.select("#preorder-" + id).text().contains("Shipped"));
            assertEquals("24.99 USD", page(get(client, "/preorders/" + id), 200).select("#preorder-price").text());

            var unsafeRedirect = submit(client, english.selectFirst("#locale-form"),
                    Map.of("return_to", "///preorders", "locale", "en"));
            assertEquals("/", unsafeRedirect.headers().firstValue("location").orElseThrow());
        } finally {
            preorders.delete(id);
        }
    }

    private HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(server.getURI().resolve(path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> submit(HttpClient client, Element form, Map<String, String> values) throws Exception {
        var fields = form.select("input[type=hidden]").stream()
                .collect(Collectors.toMap(input -> input.attr("name"), Element::val));
        fields.putAll(values);
        String encoded = fields.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        var request = HttpRequest.newBuilder(server.getURI().resolve(form.attr("action")))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(encoded)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private Document page(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode(), response::body);
        return Jsoup.parse(response.body());
    }
}
