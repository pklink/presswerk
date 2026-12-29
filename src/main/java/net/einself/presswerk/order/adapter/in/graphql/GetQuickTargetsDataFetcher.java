package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.port.in.GetQuickTargets;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.List;

@PrimaryAdapter
@Singleton
final class GetQuickTargetsDataFetcher implements DataFetcher<List<Order.Status>> {
    private final GetQuickTargets getQuickTargets;

    GetQuickTargetsDataFetcher(GetQuickTargets getQuickTargets) {
        this.getQuickTargets = getQuickTargets;
    }

    @Override
    public List<Order.Status> get(DataFetchingEnvironment env) {
        return getQuickTargets.execute(env.<Order>getSource().status());
    }
}
