package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.order.application.port.out.OrderStore;

import java.util.List;
import java.util.function.Supplier;

import static net.einself.presswerk.order.application.internal.OrderErrors.DUPLICATE;

final class OrderWriteOperation {
    private OrderWriteOperation() {}

    static OrderWriteResult execute(OrderStore store, Supplier<OrderWriteResult> write) {
        try {
            return store.inWriteTransaction(write);
        } catch (OrderStore.Duplicate e) {
            return new OrderWriteResult(null, List.of(DUPLICATE));
        }
    }
}
