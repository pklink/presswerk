package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.port.in.GetQuickTargets;

import java.util.List;

@Singleton
final class GetQuickTargetsDataFetcher implements DataFetcher<List<Preorder.Status>> {
    private final GetQuickTargets getQuickTargets;

    GetQuickTargetsDataFetcher(GetQuickTargets getQuickTargets) {
        this.getQuickTargets = getQuickTargets;
    }

    @Override
    public List<Preorder.Status> get(DataFetchingEnvironment env) {
        return getQuickTargets.execute(env.<Preorder>getSource().status());
    }
}
