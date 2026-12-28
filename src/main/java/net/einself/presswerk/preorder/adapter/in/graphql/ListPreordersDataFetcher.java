package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.port.in.ListPreorders;

import java.util.List;

@Singleton
final class ListPreordersDataFetcher implements DataFetcher<List<Preorder>> {
    private final ListPreorders listPreorders;

    ListPreordersDataFetcher(ListPreorders listPreorders) {
        this.listPreorders = listPreorders;
    }

    @Override
    public List<Preorder> get(DataFetchingEnvironment env) {
        return listPreorders.execute(env.getArgument("q"), env.getArgument("status"), env.getArgument("sort"));
    }
}
