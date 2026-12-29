package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.port.in.ValidateOrder;
import net.einself.presswerk.order.application.port.out.OrderStore;
import net.einself.presswerk.order.application.port.out.OrderStore.Details;
import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.Map;

import static net.einself.presswerk.order.application.internal.OrderErrors.DUPLICATE;
import static net.einself.presswerk.order.application.internal.OrderErrors.NOT_FOUND;

@Application
public final class ValidateOrderService implements ValidateOrder {
    private final OrderStore store;

    public ValidateOrderService(OrderStore store) {
        this.store = store;
    }

    @Override
    public List<FieldError> execute(Long id, Map<String, ?> input) {
        OrderDraft draft = OrderDraft.parse(input, id == null);
        if (!draft.errors().isEmpty()) {
            return draft.errors();
        }
        Order existing = id == null ? null : store.findById(id).orElse(null);
        if (id != null && existing == null) {
            return List.of(NOT_FOUND);
        }
        Details details = existing == null ? draft.details() : draft.applyTo(existing);
        return store.duplicate(id, details.artist(), details.album()) ? List.of(DUPLICATE) : List.of();
    }
}
