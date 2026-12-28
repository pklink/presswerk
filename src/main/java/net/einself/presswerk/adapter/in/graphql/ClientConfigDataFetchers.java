package net.einself.presswerk.adapter.in.graphql;

import graphql.schema.DataFetchingEnvironment;
import graphql.schema.idl.TypeRuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.settings.ClientConfig;
import net.einself.presswerk.settings.Currencies;
import net.einself.presswerk.settings.GetClientConfig;
import net.einself.presswerk.settings.SaveClientConfig;
import net.einself.presswerk.settings.SaveClientConfig.Edit;

import java.util.List;
import java.util.Map;

@Singleton
class ClientConfigDataFetchers {
    private final GetClientConfig getClientConfig;
    private final SaveClientConfig saveClientConfig;

    ClientConfigDataFetchers(GetClientConfig getClientConfig, SaveClientConfig saveClientConfig) {
        this.getClientConfig = getClientConfig;
        this.saveClientConfig = saveClientConfig;
    }

    ClientConfig clientConfig(DataFetchingEnvironment env) {
        return getClientConfig.execute();
    }

    ClientConfig.WriteResult saveClientConfig(DataFetchingEnvironment env) {
        Map<String, Map<String, String>> input = env.getArgument("input");
        return saveClientConfig.execute(edit(input.get("language")), edit(input.get("currency")));
    }

    TypeRuntimeWiring.Builder fields(TypeRuntimeWiring.Builder type) {
        return type
                .dataFetcher("availableCurrencies", env -> Currencies.AVAILABLE)
                .dataFetcher("preferredLanguages", env -> List.of(env.<ClientConfig>getSource().language().value()))
                .dataFetcher("currency", env -> env.<ClientConfig>getSource().currency().value())
                .dataFetcher("languageVersion", env -> env.<ClientConfig>getSource().language().version())
                .dataFetcher("currencyVersion", env -> env.<ClientConfig>getSource().currency().version());
    }

    private static Edit edit(Map<String, String> input) {
        return input == null ? null : new Edit(input.get("value"), input.get("expectedVersion"));
    }
}
