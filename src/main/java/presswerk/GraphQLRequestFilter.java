package presswerk;

import io.micronaut.context.annotation.Value;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.http.annotation.ServerFilter;
import io.micronaut.http.server.util.HttpHostResolver;

@ServerFilter(GraphQLEndpoint.PATH)
class GraphQLRequestFilter {
    private final HttpHostResolver hosts;
    private final String publicOrigin;

    GraphQLRequestFilter(HttpHostResolver hosts, @Value("${presswerk.public-origin:}") String publicOrigin) {
        this.hosts = hosts;
        this.publicOrigin = publicOrigin;
    }

    @RequestFilter
    @Nullable HttpResponse<?> requireJsonPost(HttpRequest<?> request) {
        if (request.getMethod() != HttpMethod.POST) {
            return HttpResponse.status(HttpStatus.METHOD_NOT_ALLOWED).header("Allow", "POST");
        }
        if (request.getContentType().filter(MediaType.APPLICATION_JSON_TYPE::equals).isEmpty()) {
            return HttpResponse.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        }
        String fetchSite = request.getHeaders().get("Sec-Fetch-Site");
        if (fetchSite != null && !fetchSite.equals("same-origin") && !fetchSite.equals("none")) {
            return HttpResponse.status(HttpStatus.FORBIDDEN);
        }
        if (request.getOrigin().filter(origin -> !origin.equalsIgnoreCase(
                publicOrigin.isEmpty() ? hosts.resolve(request) : publicOrigin)).isPresent()) {
            return HttpResponse.status(HttpStatus.FORBIDDEN);
        }
        return null;
    }
}
