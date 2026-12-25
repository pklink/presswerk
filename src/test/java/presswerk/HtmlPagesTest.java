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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
        return Map.of("presswerk.database-path", temp.resolve("html.db").toString(),
                "presswerk.default-locale", "de", "presswerk.currency", "USD", "micronaut.server.port", "-1");
    }

    @Test
    void servesVueOnlyOnKnownNavigationRoutesAndPackagesItsAssets() throws Exception {
        try (var client = browser()) {
            var entry = get(client, "/app");
            var preview = page(entry, 200);
            assertEquals("no-cache", entry.headers().firstValue("Cache-Control").orElseThrow());
            var trailingSlash = get(client, "/app/");
            assertEquals(200, trailingSlash.statusCode());
            assertEquals(entry.body(), trailingSlash.body());
            for (String path : new String[]{"/app/preorders", "/app/preorders/42", "/app/preorders/-1",
                    "/app/preorders/new", "/app/preorders/42/edit", "/app/preorders/42/delete"}) {
                var deepLink = get(client, path);
                assertEquals(200, deepLink.statusCode(), path);
                assertEquals(entry.body(), deepLink.body());
            }
            assertTrue(preview.selectFirst("#app").children().isEmpty());

            var js = get(client, preview.selectFirst("script[type=module]").attr("src"));
            assertEquals(200, js.statusCode());
            assertTrue(js.headers().firstValue("Content-Type").orElseThrow().contains("javascript"));
            var css = get(client, preview.selectFirst("link[rel=stylesheet]").attr("href"));
            assertEquals(200, css.statusCode());
            assertTrue(css.body().contains(".min-h-dvh"));
            assertTrue(css.body().contains(".vinyl"));

            assertEquals(404, get(client, "/app/unknown").statusCode());
            assertEquals(404, get(client, "/app/preorders/new/edit").statusCode());
            assertEquals(404, get(client, "/app/preorders/42/status").statusCode());
            assertEquals(404, get(client, "/app/assets/missing.js").statusCode());
            assertEquals(405, get(client, "/graphql").statusCode());
            assertEquals(1, page(get(client, "/"), 200).select("#dashboard").size());
        }
    }

    @Test
    void switchesLanguageAndReturnsToTheSpaWithFilters() throws Exception {
        try (var client = browser()) {
            var json = new ObjectMapper();
            var response = get(client, "/client-config");
            assertEquals(200, response.statusCode());
            String token = json.readTree(response.body()).path("csrfToken").asString();
            String path = "/app/preorders?q=Artist%20Name&status=shipped&sort=artist";
            var change = submit(client, "/locale", Map.of("_csrf", token, "return_to", path, "locale", "en"));
            assertEquals(303, change.statusCode());
            assertEquals(path, change.headers().firstValue("location").orElseThrow());
            assertEquals("en", json.readTree(get(client, "/client-config").body()).path("language").asString());
            assertEquals("en", page(get(client, "/"), 200).selectFirst("html").attr("lang"));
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

            var bootstrap = get(client, "/client-config");
            assertEquals(200, bootstrap.statusCode(), bootstrap::body);
            var config = new ObjectMapper().readTree(bootstrap.body());
            assertEquals("en", config.path("language").asString());
            assertEquals(english.selectFirst("meta[name=csrf-token]").attr("content"),
                    config.path("csrfToken").asString());

            var unsafeRedirect = submit(client, english.selectFirst("#locale-form"),
                    Map.of("return_to", "///preorders", "locale", "en"));
            assertEquals("/", unsafeRedirect.headers().firstValue("location").orElseThrow());
        } finally {
            preorders.delete(id);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "de"})
    void createsEditsAndConfirmsDeletionUsingForms(String language) throws Exception {
        try (var client = browser(); var otherBrowser = browser()) {
            var start = page(get(client, "/preorders/new"), 200);
            assertEquals(303, submit(client, start.selectFirst("#locale-form"), Map.of("locale", language)).statusCode());
            var editor = page(get(client, "/preorders/new"), 200);
            var form = editor.selectFirst("#preorder-form");
            assertEquals(language, editor.selectFirst("html").attr("lang"));
            assertEquals("preordered", editor.selectFirst("#status option[selected]").val());
            assertEquals(language.equals("de") ? "Preis (USD)" : "Price (USD)", editor.select("label[for=price]").text());

            var badToken = Map.of("_csrf", "wrong", "album", "Forged");
            assertEquals(403, submit(client, form, badToken).statusCode());
            assertEquals(403, submit(otherBrowser, form, Map.of("album", "Forged")).statusCode());
            var invalid = page(submit(client, form, Map.of("album", "Form test", "price", "25.999")), 422);
            assertEquals("Form test", invalid.selectFirst("#album").val());
            assertEquals("true", invalid.selectFirst("#price").attr("aria-invalid"));
            assertEquals(language.equals("de") ? "Der Preis darf höchstens 2 Dezimalstellen haben."
                    : "Price must have at most 2 decimal places.", invalid.select("#price-errors").text());

            var created = submit(client, form, Map.of("album", "Form test", "artist", "Artist", "price", "25.99"));
            assertEquals(303, created.statusCode(), created::body);
            String path = created.headers().firstValue("location").orElseThrow();
            var detail = page(get(client, path), 200);
            assertEquals(language.equals("de") ? "25,99 USD" : "25.99 USD", detail.select("#preorder-price").text());
            assertEquals(language.equals("de") ? "Vorbestellung gespeichert." : "Preorder saved.",
                    detail.select("#page-notice").text());
            var edit = page(get(client, path + "/edit"), 200);
            assertEquals(language.equals("de") ? "Preis (USD)" : "Price (USD)", edit.select("label[for=price]").text());
            assertEquals("25.99", edit.selectFirst("#price").val());
            assertEquals("Artist", edit.selectFirst("#artist-suggestions option").val());
            String changed = "Changed form title " + language;
            var updated = submit(client, edit.selectFirst("#preorder-form"),
                    Map.of("album", changed, "price", "21.50"));
            assertEquals(303, updated.statusCode(), updated::body);
            var filtered = page(get(client, "/preorders?q=Changed&status=preordered&sort=artist"), 200);
            assertEquals(changed, filtered.select("#preorders tbody a").text());
            var empty = page(get(client, "/preorders?q=Nothing"), 200);
            assertTrue(empty.select("#preorders tbody a").isEmpty());
            assertTrue(empty.selectFirst("#preorder-results").hasAttr("hidden"));

            var detailWithChange = page(get(client, path), 200);
            var confirmation = page(get(client, detailWithChange.selectFirst("#delete-preorder").attr("href")), 200);
            assertEquals(changed, confirmation.select("#delete-confirmation p span").text());
            page(get(client, path), 200);
            var delete = confirmation.selectFirst("#delete-form");
            assertEquals(403, submit(client, delete, Map.of("_csrf", "")).statusCode());
            assertEquals(303, submit(client, delete, Map.of()).statusCode());
            assertEquals(404, get(client, path).statusCode());
        }
    }

    @Test
    void aStaleEditKeepsTheDraftWithoutOverwritingAnotherTabsPrice() throws Exception {
        long id = preorders.create(Map.of("album", "Two-tab edit", "price", "24.99")).preorder().id();
        try (var client = browser()) {
            String editPath = "/preorders/" + id + "/edit";
            var firstTab = page(get(client, editPath), 200).selectFirst("#preorder-form");
            var secondTab = page(get(client, editPath), 200).selectFirst("#preorder-form");
            assertEquals(303, submit(client, firstTab, Map.of("album", "Two-tab edit", "price", "29.99")).statusCode());
            var conflict = page(submit(client, secondTab,
                    Map.of("album", "Two-tab edit", "price", "24.99", "notes", "Keep this draft")), 409);

            var notice = conflict.selectFirst("#edit-conflict");
            assertTrue(!notice.hasAttr("hidden"));
            assertEquals("Keep this draft", conflict.selectFirst("#notes").val());
            assertEquals(secondTab.selectFirst("[name=version]").val(), conflict.selectFirst("[name=version]").val());
            assertEquals(editPath, notice.selectFirst("a").attr("href"));
            var current = page(get(client, editPath), 200);
            assertEquals("29.99", current.selectFirst("#price").val());
            assertEquals("", current.selectFirst("#notes").val());
            assertEquals(303, submit(client, current.selectFirst("#preorder-form"),
                    Map.of("album", "Two-tab edit", "price", "29.99", "notes", "Keep this draft")).statusCode());
            assertEquals("Keep this draft", preorders.find(id).notes());
            assertEquals("29.99", preorders.find(id).price().toPlainString());
        } finally {
            preorders.delete(id);
        }
    }

    @Test
    void aStaleStatusFormCannotOverwriteAChangeFromAnotherTab() throws Exception {
        long id = preorders.create(Map.of("album", "Status form")).preorder().id();
        try (var client = browser()) {
            String path = "/preorders/" + id;
            var detail = page(get(client, path), 200);
            var firstTab = detail.select("#preorder-status-actions form").getFirst();
            var staleTab = detail.select("#preorder-status-actions form").getLast();
            var staleEdit = page(get(client, path + "/edit"), 200).selectFirst("#preorder-form");
            assertEquals(303, submit(client, firstTab, Map.of()).statusCode());
            assertEquals("Versendet", page(get(client, path), 200).select("#preorder-status").text());
            assertTrue(page(submit(client, staleTab, Map.of()), 409).select("#status-errors").text()
                    .contains("Bitte neu laden"));
            assertEquals(409, submit(client, staleEdit, Map.of("album", "Status form edited", "status", "preordered"))
                    .statusCode());
            assertEquals("Versendet", page(get(client, path), 200).select("#preorder-status").text());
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
        return submit(client, form.attr("action"), fields);
    }

    private HttpResponse<String> submit(HttpClient client, String path, Map<String, String> fields) throws Exception {
        String encoded = fields.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        var request = HttpRequest.newBuilder(server.getURI().resolve(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(encoded)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private Document page(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode(), response::body);
        return Jsoup.parse(response.body());
    }
}
