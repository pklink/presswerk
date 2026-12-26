package presswerk;

import io.micronaut.context.annotation.Value;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.server.types.files.StreamedFile;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Map;

@Controller
class SpaPages {
    private final UiSession sessions;
    private final Path indexFile;

    SpaPages(UiSession sessions, @Value("${presswerk.frontend-dist-directory}") String frontendDistDirectory) {
        this.sessions = sessions;
        this.indexFile = Path.of(frontendDistDirectory, "index.html");
    }

    @Get(uris = {"/", "/preorders", "/preorders/{id:-?[0-9]+}", "/preorders/new",
            "/preorders/{id:-?[0-9]+}/edit", "/preorders/{id:-?[0-9]+}/delete"}, produces = MediaType.TEXT_HTML)
    HttpResponse<StreamedFile> index() throws IOException {
        try {
            return HttpResponse.ok(new StreamedFile(Files.newInputStream(indexFile), MediaType.TEXT_HTML_TYPE))
                    .header(HttpHeaders.CACHE_CONTROL, "no-cache");
        } catch (NoSuchFileException missing) {
            return HttpResponse.notFound();
        }
    }

    @Post(uri = "/locale", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> locale(HttpRequest<?> request, @Body Map<String, String> form) {
        var session = sessions.checkCsrf(request, form.get("_csrf"));
        sessions.setLanguage(session, form.get("locale"));
        String accept = request.getHeaders().get(HttpHeaders.ACCEPT);
        if (accept != null && accept.contains(MediaType.APPLICATION_JSON)) {
            return HttpResponse.noContent();
        }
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
