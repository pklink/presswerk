package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.port.in.ValidateOrder;
import net.einself.presswerk.order.application.port.out.OrderStore;
import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.einself.presswerk.order.application.internal.OrderErrors.NOT_FOUND;

@Application
public final class ValidateOrderService implements ValidateOrder {
    private final OrderStore store;

    public ValidateOrderService(OrderStore store) {
        this.store = store;
    }

    @Override
    public List<FieldError> execute(UUID id, Map<String, ?> input) {
        OrderDraft draft = OrderDraft.parse(input, id == null);
        if (!draft.errors().isEmpty()) {
            return draft.errors();
        }
        if (id != null && store.findById(id).isEmpty()) {
            return List.of(NOT_FOUND);
        }
        return List.of();
    }
}
