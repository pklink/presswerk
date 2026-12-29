package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderWriteResult;

import java.util.UUID;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface QuickUpdateOrderStatus {
    OrderWriteResult execute(UUID id, Order.Status expected, Order.Status target);
}
