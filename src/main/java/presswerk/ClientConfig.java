package presswerk;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;

@Controller("/client-config")
class ClientConfig {
    public record Config(String language, String currency) {}

    private final UiSettings settings;

    ClientConfig(UiSettings settings) {
        this.settings = settings;
    }

    @Get(produces = MediaType.APPLICATION_JSON)
    HttpResponse<Config> config() {
        return HttpResponse.ok(new Config(settings.language, settings.currency)).header("Cache-Control", "no-store");
    }
}
