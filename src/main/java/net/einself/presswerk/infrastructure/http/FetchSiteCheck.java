package net.einself.presswerk.infrastructure.http;

import io.micronaut.http.HttpRequest;
import jakarta.inject.Singleton;

import java.util.function.Predicate;

@Singleton
final class FetchSiteCheck implements Predicate<HttpRequest<?>> {
    @Override
    public boolean test(HttpRequest<?> request) {
        String fetchSite = request.getHeaders().get("Sec-Fetch-Site");
        return fetchSite == null || fetchSite.equals("same-origin") || fetchSite.equals("none");
    }
}
