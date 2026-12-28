package net.einself.presswerk.infrastructure.http;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.MediaType;
import jakarta.inject.Singleton;

import java.util.function.Predicate;

@Singleton
final class JsonContentTypeCheck implements Predicate<HttpRequest<?>> {
    @Override
    public boolean test(HttpRequest<?> request) {
        return request.getContentType().filter(MediaType.APPLICATION_JSON_TYPE::equals).isPresent();
    }
}
