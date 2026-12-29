package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.in.QuickUpdateOrderStatus;
import net.einself.presswerk.order.application.port.out.OrderStore;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.UUID;

import static net.einself.presswerk.order.application.internal.OrderDraft.Field.STATUS;

@Application
public final class QuickUpdateOrderStatusService implements QuickUpdateOrderStatus {
    private final OrderStore store;

    public QuickUpdateOrderStatusService(OrderStore store) {
        this.store = store;
    }

    @Override
    public OrderWriteResult execute(UUID id, Order.Status expected, Order.Status target) {
        if (!expected.quickTargets().contains(target)) {
            return new OrderWriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.INVALID_TRANSITION)));
        }
        return store.inWriteTransaction(() -> {
            if (!store.updateStatus(id, expected, target)) {
                return new OrderWriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.CONFLICT)));
            }
            return new OrderWriteResult(store.findById(id).orElseThrow(), List.of());
        });
    }
}
