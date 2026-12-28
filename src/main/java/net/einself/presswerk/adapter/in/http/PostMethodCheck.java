package net.einself.presswerk.adapter.in.http;

import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import jakarta.inject.Singleton;

import java.util.function.Predicate;

@Singleton
final class PostMethodCheck implements Predicate<HttpRequest<?>> {
    @Override
    public boolean test(HttpRequest<?> request) {
        return request.getMethod() == HttpMethod.POST;
    }
}
