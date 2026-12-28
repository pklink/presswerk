package net.einself.presswerk.infrastructure.http;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OriginCheckTest {
    private static final String INTERNAL_ORIGIN = "http://presswerk.internal:4000";
    private static final String PUBLIC_ORIGIN = "https://presswerk.example.test";

    @ParameterizedTest
    @CsvSource({
            "'', , true",
            "'', http://PRESSWERK.internal:4000, true",
            "'', http://presswerk.internal:4001, false",
            "'', null, false",
            PUBLIC_ORIGIN + ", " + PUBLIC_ORIGIN + ", true",
            PUBLIC_ORIGIN + ", " + INTERNAL_ORIGIN + ", false"
    })
    void checksOriginAgainstConfiguredOrResolvedOrigin(String publicOrigin, String origin, boolean expected) {
        // Arrange
        OriginCheck check = new OriginCheck(request -> INTERNAL_ORIGIN, publicOrigin);
        MutableHttpRequest<?> request = HttpRequest.create(HttpMethod.POST, "/graphql");
        if (origin != null) {
            request.header(HttpHeaders.ORIGIN, origin);
        }

        // Act
        boolean accepted = check.test(request);

        // Assert
        assertEquals(expected, accepted);
    }
}
