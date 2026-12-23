package presswerk;

import io.micronaut.context.annotation.Value;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.session.Session;
import io.micronaut.session.SessionStore;
import io.micronaut.session.http.SessionForRequest;
import io.micronaut.views.ModelAndView;
import jakarta.inject.Singleton;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Singleton
class UiPages {
    private final UiSettings settings;
    private final SessionStore<?> sessions;
    private final String graphqlPath;

    UiPages(UiSettings settings, SessionStore<?> sessions, @Value("${graphql.path:/graphql}") String graphqlPath) {
        this.settings = settings;
        this.sessions = sessions;
        this.graphqlPath = graphqlPath;
    }

    HttpResponse<ModelAndView<Map<String, Object>>> render(
            HttpRequest<?> request, HttpStatus status, String template, String returnTo, Map<String, ?> content) {
        Session session = SessionForRequest.findOrCreate(request, sessions);
        String language = session.get("language", String.class).orElse(settings.language);
        String token = session.get("csrf", String.class).orElseGet(() -> {
            String created = UUID.randomUUID().toString();
            session.put("csrf", created);
            return created;
        });
        var model = new HashMap<String, Object>(content);
        model.put("text", new UiText(language, settings.currency));
        model.put("csrf", token);
        model.put("graphqlPath", graphqlPath);
        model.put("errorCodes", Preorders.ErrorCode.values());
        model.put("returnTo", returnTo);
        session.get("notice", String.class).ifPresent(notice -> {
            model.put("notice", notice);
            session.remove("notice");
        });
        return HttpResponse.<ModelAndView<Map<String, Object>>>status(status)
                .header("Cache-Control", "no-store")
                .body(new ModelAndView<>(template, model));
    }

    HttpResponse<ModelAndView<Map<String, Object>>> render(HttpRequest<?> request, String template, Map<String, ?> content) {
        return render(request, HttpStatus.OK, template, request.getUri().toString(), content);
    }

    Session checkCsrf(HttpRequest<?> request, String submitted) {
        var session = SessionForRequest.find(request)
                .orElseThrow(() -> new HttpStatusException(HttpStatus.FORBIDDEN, "Invalid form token"));
        String token = session.get("csrf", String.class).orElse("");
        if (token.isEmpty() || submitted == null || !MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8), submitted.getBytes(StandardCharsets.UTF_8))) {
            throw new HttpStatusException(HttpStatus.FORBIDDEN, "Invalid form token");
        }
        return session;
    }

    HttpResponse<?> redirect(HttpRequest<?> request, String path, String notice) {
        SessionForRequest.find(request).ifPresent(session -> session.put("notice", notice));
        return HttpResponse.seeOther(URI.create(path));
    }

    URI switchLanguage(HttpRequest<?> request, Map<String, String> form) {
        var session = checkCsrf(request, form.get("_csrf"));
        String language = form.get("locale");
        session.put("language", UiSettings.supports(language) ? language : settings.language);
        String returnTo = form.getOrDefault("return_to", "/");
        try {
            URI uri = URI.create(returnTo);
            if (returnTo.startsWith("/") && !returnTo.startsWith("//")
                    && uri.getScheme() == null && uri.getRawAuthority() == null && uri.getRawFragment() == null
                    && uri.getRawPath() != null
                    && uri.getRawPath().matches("/(?:preorders(?:/new|/-?\\d+(?:/edit|/delete)?)?)?")) {
                return uri;
            }
        } catch (IllegalArgumentException ignored) {
            // Fall back to the dashboard for malformed return paths.
        }
        return URI.create("/");
    }
}
