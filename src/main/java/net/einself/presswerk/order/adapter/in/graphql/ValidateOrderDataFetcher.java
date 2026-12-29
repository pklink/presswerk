package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.port.in.ValidateOrder;
import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.List;
import java.util.UUID;

@PrimaryAdapter
@Singleton
final class ValidateOrderDataFetcher implements DataFetcher<List<FieldError>> {
    private final ValidateOrder validateOrder;

    ValidateOrderDataFetcher(ValidateOrder validateOrder) {
        this.validateOrder = validateOrder;
    }

    @Override
    public List<FieldError> get(DataFetchingEnvironment env) {
        String existingId = env.getArgument("id");
        UUID id = existingId == null ? null : OrderGraphQLId.parse(existingId);
        return existingId != null && id == null ? List.of(OrderGraphQLId.NOT_FOUND)
                : validateOrder.execute(id, env.getArgument("input"));
    }
}
