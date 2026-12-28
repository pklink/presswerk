package net.einself.presswerk.infrastructure.http;

import io.micronaut.context.annotation.Replaces;
import io.micronaut.context.annotation.Value;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.annotation.ServerFilter;
import io.micronaut.http.server.HttpServerConfiguration;
import io.micronaut.http.server.cors.CorsFilter;
import io.micronaut.http.server.util.HttpHostResolver;
import io.micronaut.web.router.Router;
import io.micronaut.web.router.resource.StaticResourceResolver;
import org.jspecify.annotations.NullMarked;

import static io.micronaut.http.annotation.Filter.MATCH_ALL_PATTERN;

@Replaces(CorsFilter.class)
@ServerFilter(MATCH_ALL_PATTERN)
class PresswerkCorsFilter extends CorsFilter {
    private final String publicOrigin;

    PresswerkCorsFilter(HttpServerConfiguration.CorsConfiguration corsConfiguration,
                        StaticResourceResolver staticResourceResolver, Router router, HttpHostResolver hosts,
                        @Value("${presswerk.public-origin:}") String publicOrigin) {
        super(corsConfiguration, staticResourceResolver, router, hosts);
        this.publicOrigin = publicOrigin;
    }

    @Override
    @NullMarked
    protected boolean shouldDenyToPreventDriveByLocalhostAttack(String origin, HttpRequest<?> request) {
        // A proxy can reach GraphQL over loopback even when the browser is on the configured public origin.
        if (!publicOrigin.isEmpty() && publicOrigin.equalsIgnoreCase(origin)
                && GraphQLEndpoint.PATH.equals(request.getPath())) {
            return false;
        }
        return super.shouldDenyToPreventDriveByLocalhostAttack(origin, request);
    }
}
