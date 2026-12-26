package presswerk;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Post;

import java.net.URI;
import java.util.Map;

@Controller
class LocaleController {
    private final UiSession sessions;

    LocaleController(UiSession sessions) {
        this.sessions = sessions;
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
