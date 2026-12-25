package presswerk;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;

@Controller("/client-config")
class ClientConfig {
    public record Config(String graphqlPath, String csrfToken, String language, String currency) {}

    private final UiSession sessions;
    private final UiSettings settings;

    ClientConfig(UiSession sessions, UiSettings settings) {
        this.sessions = sessions;
        this.settings = settings;
    }

    @Get(produces = MediaType.APPLICATION_JSON)
    HttpResponse<Config> config(HttpRequest<?> request) {
        var session = sessions.getOrCreate(request);
        return HttpResponse.ok(new Config(settings.graphqlPath, sessions.csrfToken(session),
                sessions.language(session), settings.currency)).header("Cache-Control", "no-store");
    }
}
