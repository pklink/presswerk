package net.einself.presswerk.infrastructure.http;

import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FetchSiteCheckTest {
    private final FetchSiteCheck check = new FetchSiteCheck();

    @ParameterizedTest
    @CsvSource({
            ", true",
            "'', false",
            "same-origin, true",
            "none, true",
            "same-site, false",
            "cross-site, false"
    })
    void checksFetchSiteHeader(String fetchSite, boolean expected) {
        // Arrange
        MutableHttpRequest<?> request = HttpRequest.create(HttpMethod.POST, "/graphql");
        if (fetchSite != null) {
            request.header("Sec-Fetch-Site", fetchSite);
        }

        // Act
        boolean accepted = check.test(request);

        // Assert
        assertEquals(expected, accepted);
    }
}
