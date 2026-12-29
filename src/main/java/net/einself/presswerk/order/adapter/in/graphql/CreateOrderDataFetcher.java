package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.CreateOrder;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

@PrimaryAdapter
@Singleton
final class CreateOrderDataFetcher implements DataFetcher<OrderWriteResult> {
    private final CreateOrder createOrder;

    CreateOrderDataFetcher(CreateOrder createOrder) {
        this.createOrder = createOrder;
    }

    @Override
    public OrderWriteResult get(DataFetchingEnvironment env) {
        return createOrder.execute(env.getArgument("input"));
    }
}
