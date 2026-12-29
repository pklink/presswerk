package net.einself.presswerk.order.adapter.in.graphql;

import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherResult;
import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.port.in.GetOrder;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.Map;
import java.util.UUID;

@PrimaryAdapter
@Singleton
final class GetOrderDataFetcher implements DataFetcher<DataFetcherResult<Order>> {
    private final GetOrder getOrder;

    GetOrderDataFetcher(GetOrder getOrder) {
        this.getOrder = getOrder;
    }

    @Override
    public DataFetcherResult<Order> get(DataFetchingEnvironment env) {
        UUID id = OrderGraphQLId.parse(env.getArgument("id"));
        if (id == null) {
            return DataFetcherResult.<Order>newResult().error(GraphqlErrorBuilder.newError(env)
                    .message("Order not found")
                    .extensions(Map.of("code", ErrorCode.NOT_FOUND.name()))
                    .build()).build();
        }
        return DataFetcherResult.<Order>newResult().data(getOrder.execute(id)).build();
    }
}
