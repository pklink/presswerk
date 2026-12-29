package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderSort;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface ListOrders {
    List<Order> execute(String search, Order.Status status, OrderSort sort);
}
