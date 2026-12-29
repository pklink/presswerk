package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.port.in.DeleteOrder;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.List;
import java.util.UUID;

@PrimaryAdapter
@Singleton
final class DeleteOrderDataFetcher implements DataFetcher<DeleteOrder.Result> {
    private final DeleteOrder deleteOrder;

    DeleteOrderDataFetcher(DeleteOrder deleteOrder) {
        this.deleteOrder = deleteOrder;
    }

    @Override
    public DeleteOrder.Result get(DataFetchingEnvironment env) {
        UUID id = OrderGraphQLId.parse(env.getArgument("id"));
        return id == null ? new DeleteOrder.Result(false, List.of(OrderGraphQLId.NOT_FOUND))
                : deleteOrder.execute(id);
    }
}
