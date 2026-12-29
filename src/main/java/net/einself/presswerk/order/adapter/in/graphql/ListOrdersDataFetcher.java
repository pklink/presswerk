package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.port.in.ListOrders;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.List;

@PrimaryAdapter
@Singleton
final class ListOrdersDataFetcher implements DataFetcher<List<Order>> {
    private final ListOrders listOrders;

    ListOrdersDataFetcher(ListOrders listOrders) {
        this.listOrders = listOrders;
    }

    @Override
    public List<Order> get(DataFetchingEnvironment env) {
        return listOrders.execute(env.getArgument("q"), env.getArgument("status"), env.getArgument("sort"));
    }
}
