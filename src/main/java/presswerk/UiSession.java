package presswerk;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.session.Session;
import io.micronaut.session.SessionStore;
import io.micronaut.session.http.SessionForRequest;
import jakarta.inject.Singleton;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

@Singleton
class UiSession {
    private final SessionStore<?> sessions;
    private final UiSettings settings;

    UiSession(SessionStore<?> sessions, UiSettings settings) {
        this.sessions = sessions;
        this.settings = settings;
    }

    Session getOrCreate(HttpRequest<?> request) {
        return SessionForRequest.findOrCreate(request, sessions);
    }

    String language(Session session) {
        return session.get("language", String.class).orElse(settings.language);
    }

    void setLanguage(Session session, String language) {
        session.put("language", UiSettings.supports(language) ? language : settings.language);
    }

    String csrfToken(Session session) {
        // Concurrent requests using the same session must receive the same token.
        synchronized (session) {
            return session.get("csrf", String.class).orElseGet(() -> {
                String created = UUID.randomUUID().toString();
                session.put("csrf", created);
                return created;
            });
        }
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
}
