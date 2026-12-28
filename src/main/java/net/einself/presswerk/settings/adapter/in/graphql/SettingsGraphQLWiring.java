package net.einself.presswerk.settings.adapter.in.graphql;

import graphql.schema.AsyncDataFetcher;
import graphql.schema.idl.RuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.infrastructure.graphql.GraphQLFeature;
import net.einself.presswerk.settings.application.ClientConfig;

import java.util.List;
import java.util.concurrent.Executor;

@Singleton
class SettingsGraphQLWiring implements GraphQLFeature {
    private final GetClientConfigDataFetcher getClientConfig;
    private final SaveClientConfigDataFetcher saveClientConfig;
    private final ListAvailableCurrenciesDataFetcher listAvailableCurrencies;

    SettingsGraphQLWiring(GetClientConfigDataFetcher getClientConfig, SaveClientConfigDataFetcher saveClientConfig,
                         ListAvailableCurrenciesDataFetcher listAvailableCurrencies) {
        this.getClientConfig = getClientConfig;
        this.saveClientConfig = saveClientConfig;
        this.listAvailableCurrencies = listAvailableCurrencies;
    }

    @Override
    public void configure(RuntimeWiring.Builder wiring, Executor executor) {
        registerQueries(wiring, executor);
        registerMutations(wiring, executor);
        registerClientConfigFields(wiring);
    }

    private void registerQueries(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Query", type -> type
                .dataFetcher("clientConfig", AsyncDataFetcher.async(getClientConfig, executor)));
    }

    private void registerMutations(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Mutation", type -> type
                .dataFetcher("saveClientConfig", AsyncDataFetcher.async(saveClientConfig, executor)));
    }

    private void registerClientConfigFields(RuntimeWiring.Builder wiring) {
        wiring.type("ClientConfig", type -> type
                .dataFetcher("availableCurrencies", listAvailableCurrencies)
                .dataFetcher("preferredLanguages", env -> List.of(env.<ClientConfig>getSource().language().value()))
                .dataFetcher("currency", env -> env.<ClientConfig>getSource().currency().value())
                .dataFetcher("languageVersion", env -> env.<ClientConfig>getSource().language().version())
                .dataFetcher("currencyVersion", env -> env.<ClientConfig>getSource().currency().version()));
    }
}
