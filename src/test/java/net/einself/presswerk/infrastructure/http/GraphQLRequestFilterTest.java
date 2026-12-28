package net.einself.presswerk.infrastructure.http;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GraphQLRequestFilterTest {
    private final HttpRequest<?> request = HttpRequest.create(HttpMethod.POST, GraphQLEndpoint.PATH);
    private final PostMethodCheck postMethodCheck = mock(PostMethodCheck.class);
    private final JsonContentTypeCheck jsonContentTypeCheck = mock(JsonContentTypeCheck.class);
    private final FetchSiteCheck fetchSiteCheck = mock(FetchSiteCheck.class);
    private final OriginCheck originCheck = mock(OriginCheck.class);
    private final GraphQLRequestFilter filter =
            new GraphQLRequestFilter(postMethodCheck, jsonContentTypeCheck, fetchSiteCheck, originCheck);

    @Test
    void rejectsRequestsThatFailTheMethodCheck() {
        // Arrange
        when(postMethodCheck.test(request)).thenReturn(false);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatus());
        assertEquals("POST", response.getHeaders().get(HttpHeaders.ALLOW));
        verifyNoInteractions(jsonContentTypeCheck, fetchSiteCheck, originCheck);
    }

    @Test
    void rejectsRequestsThatFailTheContentTypeCheck() {
        // Arrange
        when(postMethodCheck.test(request)).thenReturn(true);
        when(jsonContentTypeCheck.test(request)).thenReturn(false);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, response.getStatus());
        verifyNoInteractions(fetchSiteCheck, originCheck);
    }

    @Test
    void rejectsRequestsThatFailTheFetchSiteCheck() {
        // Arrange
        when(postMethodCheck.test(request)).thenReturn(true);
        when(jsonContentTypeCheck.test(request)).thenReturn(true);
        when(fetchSiteCheck.test(request)).thenReturn(false);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, response.getStatus());
        verifyNoInteractions(originCheck);
    }

    @Test
    void rejectsRequestsThatFailTheOriginCheck() {
        // Arrange
        when(postMethodCheck.test(request)).thenReturn(true);
        when(jsonContentTypeCheck.test(request)).thenReturn(true);
        when(fetchSiteCheck.test(request)).thenReturn(true);
        when(originCheck.test(request)).thenReturn(false);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, response.getStatus());
    }

    @Test
    void acceptsRequestsThatPassAllChecks() {
        // Arrange
        when(postMethodCheck.test(request)).thenReturn(true);
        when(jsonContentTypeCheck.test(request)).thenReturn(true);
        when(fetchSiteCheck.test(request)).thenReturn(true);
        when(originCheck.test(request)).thenReturn(true);

        // Act
        HttpResponse<?> response = filter.requireJsonPost(request);

        // Assert
        assertNull(response);
    }
}
