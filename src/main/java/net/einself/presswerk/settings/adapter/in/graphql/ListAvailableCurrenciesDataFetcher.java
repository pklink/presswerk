package net.einself.presswerk.settings.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.settings.application.port.in.ListAvailableCurrencies;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.List;

@PrimaryAdapter
@Singleton
final class ListAvailableCurrenciesDataFetcher implements DataFetcher<List<String>> {
    private final ListAvailableCurrencies listAvailableCurrencies;

    ListAvailableCurrenciesDataFetcher(ListAvailableCurrencies listAvailableCurrencies) {
        this.listAvailableCurrencies = listAvailableCurrencies;
    }

    @Override
    public List<String> get(DataFetchingEnvironment env) {
        return listAvailableCurrencies.execute();
    }
}
