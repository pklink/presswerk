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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;

@Factory
class PreorderGraphQL {
    @Singleton
    GraphQL graphQL(Preorders preorders, PreorderRepository repository,
                    LanguageValidator languageValidator, CurrencyValidator currencyValidator,
                    @Named(TaskExecutors.BLOCKING) Executor executor)
            throws IOException {
        RuntimeWiring wiring = RuntimeWiring.newRuntimeWiring()
                .type("Status", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorder.Status.class)))
                .type("Sort", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorders.Sort.class)))
                .type("ErrorCode", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorders.ErrorCode.class)))
                .type("Query", type -> type
                        .dataFetcher("clientConfig", AsyncDataFetcher.async(env -> repository.clientConfig(), executor))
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
                        .dataFetcher("availableCurrencies", env -> Currencies.AVAILABLE)
                        .dataFetcher("preferredLanguages", env -> List.of(env.<ClientConfig>getSource().language().value()))
                        .dataFetcher("currency", env -> env.<ClientConfig>getSource().currency().value())
                        .dataFetcher("languageVersion", env -> env.<ClientConfig>getSource().language().version())
                        .dataFetcher("currencyVersion", env -> env.<ClientConfig>getSource().currency().version()))
                .type("Mutation", type -> type
                        .dataFetcher("saveClientConfig", AsyncDataFetcher.async(env -> {
                            Map<String, Map<String, String>> input = env.getArgument("input");
                            List<ClientConfig.Change> changes = new ArrayList<>();
                            List<Preorders.FieldError> errors = new ArrayList<>();
                            Map<String, String> language = input.get("language");
                            if (language != null) {
                                String value = language.get("value");
                                addSettingChange("language", languageValidator.isValid(value) ? value : null,
                                        language.get("expectedVersion"), changes, errors);
                            }
                            Map<String, String> currency = input.get("currency");
                            if (currency != null) {
                                addSettingChange("currency", currencyValidator.validCode(currency.get("value")),
                                        currency.get("expectedVersion"), changes, errors);
                            }
                            if (!errors.isEmpty()) {
                                return new ClientConfig.WriteResult(null, errors);
                            }
                            return repository.saveClientConfig(changes);
                        }, executor))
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
        try (InputStreamReader reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/preorders.graphqls")), StandardCharsets.UTF_8)) {
            return GraphQL.newGraphQL(new SchemaGenerator().makeExecutableSchema(
                    new SchemaParser().parse(reader), wiring)).build();
        }
    }

    private static void addSettingChange(String key, String value, String expectedVersion,
                                         List<ClientConfig.Change> changes, List<Preorders.FieldError> errors) {
        if (value == null) {
            errors.add(new Preorders.FieldError(key, Preorders.ErrorCode.INVALID));
            return;
        }
        try {
            changes.add(new ClientConfig.Change(key, value, id(expectedVersion)));
        } catch (NumberFormatException e) {
            errors.add(new Preorders.FieldError(key, Preorders.ErrorCode.STALE_EDIT));
        }
    }

    private static long id(String value) {
        return Long.parseLong(value);
    }
}
