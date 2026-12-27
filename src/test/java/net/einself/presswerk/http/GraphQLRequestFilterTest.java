package net.einself.presswerk.http;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.MutableHttpRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GraphQLRequestFilterTest {
    private static final String INTERNAL_ORIGIN = "http://presswerk.internal:4000";
    private final GraphQLRequestFilter filter = createFilter("");

    @ParameterizedTest
    @EnumSource(value = HttpMethod.class, names = "POST", mode = EnumSource.Mode.EXCLUDE)
    void rejectsNonPostRequests(HttpMethod method) {
        // Arrange
        HttpRequest<?> request = HttpRequest.create(method, GraphQLEndpoint.PATH);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatus());
        assertEquals("POST", response.getHeaders().get(HttpHeaders.ALLOW));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"text/plain", "application/x-www-form-urlencoded"})
    void rejectsPostsWithoutJsonContentType(String contentType) {
        // Arrange
        MutableHttpRequest<?> request = HttpRequest.create(HttpMethod.POST, GraphQLEndpoint.PATH);
        if (contentType != null) {
            request.header(HttpHeaders.CONTENT_TYPE, contentType);
        }

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, response.getStatus());
    }

    @Test
    void acceptsJsonWithCharsetWithoutBrowserHeaders() {
        // Arrange
        HttpRequest<?> request = HttpRequest.create(HttpMethod.POST, GraphQLEndpoint.PATH)
                .header(HttpHeaders.CONTENT_TYPE, "application/json; charset=UTF-8");

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertNull(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"same-origin", "none"})
    void acceptsAllowedFetchSites(String fetchSite) {
        // Arrange
        HttpRequest<?> request = jsonPost().header("Sec-Fetch-Site", fetchSite);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertNull(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"cross-site", "same-site"})
    void rejectsDisallowedFetchSitesEvenWithMatchingOrigin(String fetchSite) {
        // Arrange
        HttpRequest<?> request = jsonPost().header("Sec-Fetch-Site", fetchSite)
                .header(HttpHeaders.ORIGIN, INTERNAL_ORIGIN);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, response.getStatus());
    }

    @Test
    void acceptsResolvedOriginIgnoringCaseWhenNoPublicOriginIsConfigured() {
        // Arrange
        HttpRequest<?> request = jsonPost().header(HttpHeaders.ORIGIN, "http://PRESSWERK.internal:4000");

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertNull(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://presswerk.internal:4001", "null"})
    void rejectsOriginsThatDoNotMatchTheResolvedOrigin(String origin) {
        // Arrange
        HttpRequest<?> request = jsonPost().header(HttpHeaders.ORIGIN, origin);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, response.getStatus());
    }

    @Test
    void usesConfiguredPublicOriginInsteadOfResolvedOrigin() {
        // Arrange
        String publicOrigin = "https://presswerk.example.test";
        GraphQLRequestFilter configuredFilter = createFilter(publicOrigin);
        HttpRequest<?> publicRequest = jsonPost().header(HttpHeaders.ORIGIN, publicOrigin);
        HttpRequest<?> internalRequest = jsonPost().header(HttpHeaders.ORIGIN, INTERNAL_ORIGIN);

        // Act
        HttpResponse<?> publicResponse = configuredFilter.requireJsonPost(publicRequest);
        HttpResponse<?> internalResponse = configuredFilter.requireJsonPost(internalRequest);

        // Assert
        assertNull(publicResponse);
        assertEquals(HttpStatus.FORBIDDEN, internalResponse.getStatus());
    }

    private static GraphQLRequestFilter createFilter(String publicOrigin) {
        return new GraphQLRequestFilter(new PostMethodCheck(), new JsonContentTypeCheck(), new FetchSiteCheck(),
                new OriginCheck(request -> INTERNAL_ORIGIN, publicOrigin));
    }

    private static MutableHttpRequest<?> jsonPost() {
        return HttpRequest.create(HttpMethod.POST, GraphQLEndpoint.PATH).contentType(MediaType.APPLICATION_JSON_TYPE);
    }
}
