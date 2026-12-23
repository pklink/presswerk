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
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;

@Factory
class PreorderGraphQL {
    @Singleton
    GraphQL graphQL(PreorderRepository repository, @Named(TaskExecutors.BLOCKING) Executor executor)
            throws IOException {
        var wiring = RuntimeWiring.newRuntimeWiring()
                .type("Status", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorder.Status.class)))
                .type("Sort", type -> type.enumValues(new NaturalEnumValuesProvider<>(PreorderRepository.Sort.class)))
                .type("Query", type -> type
                        .dataFetcher("preorder", AsyncDataFetcher.async(
                                env -> repository.find(id(env.getArgument("id"))), executor))
                        .dataFetcher("preorders", AsyncDataFetcher.async(
                                env -> repository.list(env.getArgument("q"), env.getArgument("status"),
                                        env.getArgument("sort")), executor))
                        .dataFetcher("dashboard", AsyncDataFetcher.async(env -> Dashboard.fromReleaseOrder(
                                repository.list(null, null, PreorderRepository.Sort.RELEASE_DATE)), executor)))
                .type("Mutation", type -> type
                        .dataFetcher("createPreorder", AsyncDataFetcher.async(
                                env -> repository.insert(draft(env.getArgument("input"))), executor))
                        .dataFetcher("updatePreorder", AsyncDataFetcher.async(
                                env -> repository.update(id(env.getArgument("id")), env.getArgument("status"),
                                        price(env.getArgument("price"))), executor)))
                .type("Preorder", type -> type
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

    private static Preorder.Draft draft(Map<String, Object> input) {
        String artist = (String) input.get("artist");
        return new Preorder.Draft(artist == null || artist.isBlank() ? null : artist.strip(),
                ((String) input.get("album")).strip(), (String) input.get("shop"),
                date((String) input.get("orderedAt")), date((String) input.get("releaseDate")),
                (Preorder.Status) input.get("status"), (String) input.get("coverUrl"),
                (String) input.get("articleUrl"), (String) input.get("orderUrl"), (String) input.get("notes"),
                price((String) input.get("price")));
    }

    private static LocalDate date(String value) {
        return value == null ? null : LocalDate.parse(value);
    }

    private static BigDecimal price(String value) {
        if (value == null) {
            return null;
        }
        var price = new BigDecimal(value);
        if (price.scale() > 2 || price.signum() < 0 || price.compareTo(BigDecimal.valueOf(1_000_000_000)) >= 0) {
            throw new IllegalArgumentException("Expected a price from 0 to 999999999.99 with at most two decimal places");
        }
        return price;
    }
}
