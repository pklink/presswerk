package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.UpdateOrder;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.UUID;

@PrimaryAdapter
@Singleton
final class UpdateOrderDataFetcher implements DataFetcher<OrderWriteResult> {
    private final UpdateOrder updateOrder;

    UpdateOrderDataFetcher(UpdateOrder updateOrder) {
        this.updateOrder = updateOrder;
    }

    @Override
    public OrderWriteResult get(DataFetchingEnvironment env) {
        UUID id = OrderGraphQLId.parse(env.getArgument("id"));
        return id == null ? OrderGraphQLId.WRITE_NOT_FOUND
                : updateOrder.execute(id, env.getArgument("expectedVersion"), env.getArgument("input"));
    }
}
