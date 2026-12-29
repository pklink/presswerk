package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.order.application.Order;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface GetQuickTargets {
    List<Order.Status> execute(Order.Status status);
}
