package presswerk;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.core.order.Ordered;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.http.annotation.ServerFilter;
import io.micronaut.session.http.HttpSessionFilter;

@ServerFilter("${graphql.path:/graphql}")
class GraphQLRequestFilter implements Ordered {
    private final UiSession sessions;

    GraphQLRequestFilter(UiSession sessions) {
        this.sessions = sessions;
    }

    @Override
    public int getOrder() {
        return HttpSessionFilter.ORDER + 1;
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
        sessions.checkCsrf(request, request.getHeaders().get("X-CSRF-Token"));
        return null;
    }
}
