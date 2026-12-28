package net.einself.presswerk.infrastructure.http;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.http.annotation.ServerFilter;

@ServerFilter(GraphQLEndpoint.PATH)
class GraphQLRequestFilter {
    private final PostMethodCheck postMethodCheck;
    private final JsonContentTypeCheck jsonContentTypeCheck;
    private final FetchSiteCheck fetchSiteCheck;
    private final OriginCheck originCheck;

    GraphQLRequestFilter(PostMethodCheck postMethodCheck, JsonContentTypeCheck jsonContentTypeCheck,
                         FetchSiteCheck fetchSiteCheck, OriginCheck originCheck) {
        this.postMethodCheck = postMethodCheck;
        this.jsonContentTypeCheck = jsonContentTypeCheck;
        this.fetchSiteCheck = fetchSiteCheck;
        this.originCheck = originCheck;
    }

    @RequestFilter
    @Nullable
    HttpResponse<?> requireJsonPost(HttpRequest<?> request) {
        if (!postMethodCheck.test(request)) {
            return HttpResponse.status(HttpStatus.METHOD_NOT_ALLOWED).header("Allow", "POST");
        }
        if (!jsonContentTypeCheck.test(request)) {
            return HttpResponse.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        }
        if (!fetchSiteCheck.test(request)) {
            return HttpResponse.status(HttpStatus.FORBIDDEN);
        }
        if (!originCheck.test(request)) {
            return HttpResponse.status(HttpStatus.FORBIDDEN);
        }
        return null;
    }
}
