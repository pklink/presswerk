package presswerk;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.server.types.files.StreamedFile;

import java.net.URI;
import java.util.Map;

@Controller
class SpaPages {
    private final UiSession sessions;

    SpaPages(UiSession sessions) {
        this.sessions = sessions;
    }

    @Get(uris = {"/", "/preorders", "/preorders/{id:-?[0-9]+}", "/preorders/new",
            "/preorders/{id:-?[0-9]+}/edit", "/preorders/{id:-?[0-9]+}/delete"}, produces = MediaType.TEXT_HTML)
    HttpResponse<StreamedFile> index() {
        var index = getClass().getResourceAsStream("/spa/index.html");
        if (index == null) {
            return HttpResponse.notFound();
        }
        return HttpResponse.ok(new StreamedFile(index, MediaType.TEXT_HTML_TYPE))
                .header(HttpHeaders.CACHE_CONTROL, "no-cache");
    }

    @Post(uri = "/locale", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> locale(HttpRequest<?> request, @Body Map<String, String> form) {
        var session = sessions.checkCsrf(request, form.get("_csrf"));
        sessions.setLanguage(session, form.get("locale"));
        String returnTo = form.getOrDefault("return_to", "/");
        try {
            URI uri = URI.create(returnTo);
            if (returnTo.startsWith("/") && !returnTo.startsWith("//")
                    && uri.getRawFragment() == null && uri.getRawPath() != null
                    && uri.getRawPath().matches("/(?:preorders(?:/new|/-?\\d+(?:/edit|/delete)?)?/?)?")) {
                return HttpResponse.seeOther(uri);
            }
        } catch (IllegalArgumentException ignored) {
            // Fall back to the dashboard for malformed return paths.
        }
        return HttpResponse.seeOther(URI.create("/"));
    }
}
