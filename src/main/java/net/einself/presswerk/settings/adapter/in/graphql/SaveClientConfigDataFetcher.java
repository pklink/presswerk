package net.einself.presswerk.settings.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig.Edit;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.Map;

@PrimaryAdapter
@Singleton
final class SaveClientConfigDataFetcher implements DataFetcher<ClientConfig.WriteResult> {
    private final SaveClientConfig saveClientConfig;

    SaveClientConfigDataFetcher(SaveClientConfig saveClientConfig) {
        this.saveClientConfig = saveClientConfig;
    }

    @Override
    public ClientConfig.WriteResult get(DataFetchingEnvironment env) {
        Map<String, Map<String, String>> input = env.getArgument("input");
        return saveClientConfig.execute(edit(input.get("language")), edit(input.get("currency")));
    }

    private static Edit edit(Map<String, String> input) {
        return input == null ? null : new Edit(input.get("value"), input.get("expectedVersion"));
    }
}
