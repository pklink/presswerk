package net.einself.presswerk.settings.adapter.in.graphql;

import graphql.schema.AsyncDataFetcher;
import graphql.schema.DataFetchingEnvironment;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.TypeRuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.infrastructure.graphql.GraphQLFeature;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.in.GetClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig.Edit;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

@Singleton
class ClientConfigDataFetchers implements GraphQLFeature {
    private final GetClientConfig getClientConfig;
    private final SaveClientConfig saveClientConfig;

    ClientConfigDataFetchers(GetClientConfig getClientConfig, SaveClientConfig saveClientConfig) {
        this.getClientConfig = getClientConfig;
        this.saveClientConfig = saveClientConfig;
    }

    @Override
    public void configure(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Query", type -> type.dataFetcher("clientConfig", AsyncDataFetcher.async(this::clientConfig, executor)))
                .type("Mutation", type -> type
                        .dataFetcher("saveClientConfig", AsyncDataFetcher.async(this::saveClientConfig, executor)))
                .type("ClientConfig", this::fields);
    }

    private ClientConfig clientConfig(DataFetchingEnvironment env) {
        return getClientConfig.execute();
    }

    private ClientConfig.WriteResult saveClientConfig(DataFetchingEnvironment env) {
        Map<String, Map<String, String>> input = env.getArgument("input");
        return saveClientConfig.execute(edit(input.get("language")), edit(input.get("currency")));
    }

    private TypeRuntimeWiring.Builder fields(TypeRuntimeWiring.Builder type) {
        return type
                .dataFetcher("availableCurrencies", env -> getClientConfig.availableCurrencies())
                .dataFetcher("preferredLanguages", env -> List.of(env.<ClientConfig>getSource().language().value()))
                .dataFetcher("currency", env -> env.<ClientConfig>getSource().currency().value())
                .dataFetcher("languageVersion", env -> env.<ClientConfig>getSource().language().version())
                .dataFetcher("currencyVersion", env -> env.<ClientConfig>getSource().currency().version());
    }

    private static Edit edit(Map<String, String> input) {
        return input == null ? null : new Edit(input.get("value"), input.get("expectedVersion"));
    }
}
