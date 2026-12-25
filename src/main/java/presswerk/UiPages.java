package presswerk;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.session.http.SessionForRequest;
import io.micronaut.views.ModelAndView;
import jakarta.inject.Singleton;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

@Singleton
class UiPages {
    private final UiSettings settings;
    private final UiSession sessions;

    UiPages(UiSettings settings, UiSession sessions) {
        this.settings = settings;
        this.sessions = sessions;
    }

    HttpResponse<ModelAndView<Map<String, Object>>> render(
            HttpRequest<?> request, HttpStatus status, String template, String returnTo, Map<String, ?> content) {
        var session = sessions.getOrCreate(request);
        var model = new HashMap<String, Object>(content);
        model.put("text", new UiText(sessions.language(session), settings.currency));
        model.put("csrf", sessions.csrfToken(session));
        model.put("graphqlPath", settings.graphqlPath);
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

    HttpResponse<?> redirect(HttpRequest<?> request, String path, String notice) {
        SessionForRequest.find(request).ifPresent(session -> session.put("notice", notice));
        return HttpResponse.seeOther(URI.create(path));
    }

    URI switchLanguage(HttpRequest<?> request, Map<String, String> form) {
        var session = sessions.checkCsrf(request, form.get("_csrf"));
        String language = form.get("locale");
        session.put("language", UiSettings.supports(language) ? language : settings.language);
        String returnTo = form.getOrDefault("return_to", "/");
        try {
            URI uri = URI.create(returnTo);
            String preorderPath = "preorders(?:/new|/-?\\d+(?:/edit|/delete)?)?";
            if (returnTo.startsWith("/") && !returnTo.startsWith("//")
                    && uri.getScheme() == null && uri.getRawAuthority() == null && uri.getRawFragment() == null
                    && uri.getRawPath() != null
                    && (uri.getRawPath().matches("/(?:" + preorderPath + ")?")
                    || uri.getRawPath().matches("/app(?:/" + preorderPath + ")?/?"))) {
                return uri;
            }
        } catch (IllegalArgumentException ignored) {
            // Fall back to the dashboard for malformed return paths.
        }
        return URI.create("/");
    }
}
