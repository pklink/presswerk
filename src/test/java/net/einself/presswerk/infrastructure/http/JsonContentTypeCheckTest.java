package net.einself.presswerk.infrastructure.http;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JsonContentTypeCheckTest {
    private final JsonContentTypeCheck check = new JsonContentTypeCheck();

    @ParameterizedTest
    @CsvSource({
            "application/json, true",
            "application/json; charset=UTF-8, true",
            "text/plain, false",
            "application/x-www-form-urlencoded, false",
            ", false"
    })
    void acceptsOnlyJsonContentTypes(String contentType, boolean expected) {
        // Arrange
        MutableHttpRequest<?> request = HttpRequest.create(HttpMethod.POST, "/graphql");
        if (contentType != null) {
            request.header(HttpHeaders.CONTENT_TYPE, contentType);
        }

        // Act
        boolean accepted = check.test(request);

        // Assert
        assertEquals(expected, accepted);
    }
}
