package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.CreateOrder;
import net.einself.presswerk.order.application.port.out.OrderStore;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.Map;

@Application
public final class CreateOrderService implements CreateOrder {
    private final OrderStore store;

    public CreateOrderService(OrderStore store) {
        this.store = store;
    }

    @Override
    public OrderWriteResult execute(Map<String, ?> input) {
        OrderDraft draft = OrderDraft.parse(input, true);
        if (!draft.errors().isEmpty()) {
            return new OrderWriteResult(null, draft.errors());
        }

        return OrderWriteOperation.execute(store, () -> {
            long id = store.insert(draft.details());
            return new OrderWriteResult(store.findById(id).orElseThrow(), List.of());
        });
    }
}
