package net.einself.presswerk.infrastructure.http;

import io.micronaut.context.annotation.Value;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.server.util.HttpHostResolver;
import jakarta.inject.Singleton;

import java.util.function.Predicate;

@Singleton
final class OriginCheck implements Predicate<HttpRequest<?>> {
    private final HttpHostResolver hosts;
    private final String publicOrigin;

    OriginCheck(HttpHostResolver hosts, @Value("${presswerk.public-origin:}") String publicOrigin) {
        this.hosts = hosts;
        this.publicOrigin = publicOrigin;
    }

    @Override
    public boolean test(HttpRequest<?> request) {
        return request.getOrigin().map(origin -> {
            String expectedOrigin = publicOrigin.isEmpty() ? hosts.resolve(request) : publicOrigin;
            return origin.equalsIgnoreCase(expectedOrigin);
        }).orElse(true);
    }
}
