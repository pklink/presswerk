package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.order.application.Order;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface GetOrder {
    Order execute(long id);
}
