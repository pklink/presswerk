package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.UpdateOrder;
import net.einself.presswerk.order.application.port.out.OrderStore;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.einself.presswerk.order.application.internal.OrderErrors.NOT_FOUND;
import static net.einself.presswerk.order.application.internal.OrderErrors.STALE_EDIT;

@Application
public final class UpdateOrderService implements UpdateOrder {
    private final OrderStore store;

    public UpdateOrderService(OrderStore store) {
        this.store = store;
    }

    @Override
    public OrderWriteResult execute(UUID id, String expectedVersion, Map<String, ?> input) {
        long version;
        try {
            version = Long.parseLong(expectedVersion);
        } catch (NumberFormatException e) {
            return new OrderWriteResult(null, List.of(STALE_EDIT));
        }
        OrderDraft draft = OrderDraft.parse(input, false);
        if (!draft.errors().isEmpty()) {
            return new OrderWriteResult(null, draft.errors());
        }
        return store.inWriteTransaction(() -> update(id, version, draft));
    }

    private OrderWriteResult update(UUID id, long expectedVersion, OrderDraft draft) {
        Order existing = store.findById(id).orElse(null);
        if (existing == null) {
            return new OrderWriteResult(null, List.of(NOT_FOUND));
        }
        if (existing.version() != expectedVersion) {
            return new OrderWriteResult(null, List.of(STALE_EDIT));
        }
        if (draft.suppliedFields().isEmpty()) {
            return new OrderWriteResult(existing, List.of());
        }

        if (!store.updateDetails(id, expectedVersion, draft.applyTo(existing))) {
            return new OrderWriteResult(null, List.of(STALE_EDIT));
        }
        return new OrderWriteResult(store.findById(id).orElseThrow(), List.of());
    }
}
