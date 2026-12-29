package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.QuickUpdateOrderStatus;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.UUID;

@PrimaryAdapter
@Singleton
final class QuickUpdateOrderStatusDataFetcher implements DataFetcher<OrderWriteResult> {
    private final QuickUpdateOrderStatus quickUpdateOrderStatus;

    QuickUpdateOrderStatusDataFetcher(QuickUpdateOrderStatus quickUpdateOrderStatus) {
        this.quickUpdateOrderStatus = quickUpdateOrderStatus;
    }

    @Override
    public OrderWriteResult get(DataFetchingEnvironment env) {
        UUID id = OrderGraphQLId.parse(env.getArgument("id"));
        return id == null ? OrderGraphQLId.WRITE_NOT_FOUND
                : quickUpdateOrderStatus.execute(id, env.getArgument("expectedStatus"), env.getArgument("targetStatus"));
    }
}
