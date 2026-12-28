package net.einself.presswerk.infrastructure.http;

import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostMethodCheckTest {
    private final PostMethodCheck check = new PostMethodCheck();

    @Test
    void acceptsPost() {
        // Arrange
        HttpRequest<?> request = HttpRequest.create(HttpMethod.POST, "/graphql");

        // Act
        boolean accepted = check.test(request);

        // Assert
        assertTrue(accepted);
    }

    @ParameterizedTest
    @EnumSource(value = HttpMethod.class, names = "POST", mode = EnumSource.Mode.EXCLUDE)
    void rejectsOtherMethods(HttpMethod method) {
        // Arrange
        HttpRequest<?> request = HttpRequest.create(method, "/graphql");

        // Act
        boolean accepted = check.test(request);

        // Assert
        assertFalse(accepted);
    }
}
