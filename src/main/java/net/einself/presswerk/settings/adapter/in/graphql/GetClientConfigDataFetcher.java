package net.einself.presswerk.settings.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.port.in.GetClientConfig;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

@PrimaryAdapter
@Singleton
final class GetClientConfigDataFetcher implements DataFetcher<ClientConfig> {
    private final GetClientConfig getClientConfig;

    GetClientConfigDataFetcher(GetClientConfig getClientConfig) {
        this.getClientConfig = getClientConfig;
    }

    @Override
    public ClientConfig get(DataFetchingEnvironment env) {
        return getClientConfig.execute();
    }
}
