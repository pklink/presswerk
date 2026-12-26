package presswerk;

import graphql.GraphQL;
import graphql.schema.AsyncDataFetcher;
import graphql.schema.idl.NaturalEnumValuesProvider;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.SchemaGenerator;
import graphql.schema.idl.SchemaParser;
import io.micronaut.context.annotation.Factory;
import io.micronaut.scheduling.TaskExecutors;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;

@Factory
class PreorderGraphQL {
    @Singleton
    GraphQL graphQL(Preorders preorders, @Named(TaskExecutors.BLOCKING) Executor executor)
            throws IOException {
        var wiring = RuntimeWiring.newRuntimeWiring()
                .type("Status", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorder.Status.class)))
                .type("Sort", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorders.Sort.class)))
                .type("ErrorCode", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorders.ErrorCode.class)))
                .type("Query", type -> type
                        .dataFetcher("clientConfig", env -> Map.of())
                        .dataFetcher("preorder", AsyncDataFetcher.async(
                                env -> preorders.find(id(env.getArgument("id"))), executor))
                        .dataFetcher("preorders", AsyncDataFetcher.async(
                                env -> preorders.list(env.getArgument("q"), env.getArgument("status"),
                                        env.getArgument("sort")), executor))
                        .dataFetcher("dashboard", AsyncDataFetcher.async(env -> preorders.dashboard(), executor))
                        .dataFetcher("validatePreorder", AsyncDataFetcher.async(env -> {
                            String existingId = env.getArgument("id");
                            return preorders.validate(existingId == null ? null : id(existingId),
                                    env.getArgument("input"));
                        }, executor)))
                .type("ClientConfig", type -> type
                        .dataFetcher("preferredLanguages", env -> env.getArgument("default"))
                        .dataFetcher("currency", env -> env.getArgument("default")))
                .type("Mutation", type -> type
                        .dataFetcher("createPreorder", AsyncDataFetcher.async(
                                env -> preorders.create(env.getArgument("input")), executor))
                        .dataFetcher("updatePreorder", AsyncDataFetcher.async(
                                env -> preorders.update(id(env.getArgument("id")), env.getArgument("expectedVersion"),
                                        env.getArgument("input")), executor))
                        .dataFetcher("deletePreorder", AsyncDataFetcher.async(
                                env -> preorders.delete(id(env.getArgument("id"))), executor))
                        .dataFetcher("quickUpdateStatus", AsyncDataFetcher.async(
                                env -> preorders.quickUpdateStatus(id(env.getArgument("id")),
                                        env.getArgument("expectedStatus"), env.getArgument("targetStatus")), executor)))
                .type("Preorder", type -> type
                        .dataFetcher("quickTargets", env -> env.<Preorder>getSource().status().quickTargets())
                        .dataFetcher("orderedAt", env -> Objects.toString(env.<Preorder>getSource().orderedAt(), null))
                        .dataFetcher("releaseDate", env -> Objects.toString(env.<Preorder>getSource().releaseDate(), null))
                        .dataFetcher("insertedAt", env -> env.<Preorder>getSource().insertedAt().toString())
                        .dataFetcher("updatedAt", env -> env.<Preorder>getSource().updatedAt().toString())
                        .dataFetcher("price", env -> {
                            BigDecimal price = env.<Preorder>getSource().price();
                            return price == null ? null : price.toPlainString();
                        }))
                .build();
        try (var reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/preorders.graphqls")), StandardCharsets.UTF_8)) {
            return GraphQL.newGraphQL(new SchemaGenerator().makeExecutableSchema(
                    new SchemaParser().parse(reader), wiring)).build();
        }
    }

    private static long id(String value) {
        return Long.parseLong(value);
    }
}
