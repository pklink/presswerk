package net.einself.presswerk.infrastructure.graphql;

import graphql.GraphQL;
import graphql.schema.idl.NaturalEnumValuesProvider;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.SchemaGenerator;
import graphql.schema.idl.SchemaParser;
import io.micronaut.context.annotation.Factory;
import io.micronaut.scheduling.TaskExecutors;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

@Factory
public class GraphQLFactory {
    @Singleton
    public GraphQL graphQL(List<GraphQLFeature> features, @Named(TaskExecutors.BLOCKING) Executor executor)
            throws IOException {
        RuntimeWiring.Builder wiring = RuntimeWiring.newRuntimeWiring()
                .type("ErrorCode", type -> type.enumValues(new NaturalEnumValuesProvider<>(ErrorCode.class)));
        for (GraphQLFeature feature : features) {
            feature.configure(wiring, executor);
        }
        try (InputStreamReader reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/schema.graphqls")), StandardCharsets.UTF_8)) {
            return GraphQL.newGraphQL(new SchemaGenerator().makeExecutableSchema(
                    new SchemaParser().parse(reader), wiring.build())).build();
        }
    }
}
