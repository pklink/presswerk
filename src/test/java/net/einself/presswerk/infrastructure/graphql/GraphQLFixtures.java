package net.einself.presswerk.infrastructure.graphql;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

public final class GraphQLFixtures {
    private GraphQLFixtures() {
    }

    public static String document(String name) {
        return read(name + ".graphql");
    }

    public static String response(String name) {
        return read(name + ".json");
    }

    private static String read(String file) {
        String path = "/graphql/" + file;
        try (InputStream input = GraphQLFixtures.class.getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalArgumentException("Missing GraphQL test fixture: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read GraphQL test fixture: " + path, e);
        }
    }
}
