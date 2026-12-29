package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.port.in.DeleteOrder;
import net.einself.presswerk.order.application.port.out.OrderStore;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.UUID;

@Application
public final class DeleteOrderService implements DeleteOrder {
    private final OrderStore store;

    public DeleteOrderService(OrderStore store) {
        this.store = store;
    }

    @Override
    public Result execute(UUID id) {
        store.deleteById(id);
        return new Result(true, List.of());
    }
}
