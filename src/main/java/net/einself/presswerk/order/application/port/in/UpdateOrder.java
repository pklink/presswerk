package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.order.application.OrderWriteResult;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Map;

@PrimaryPort
public interface UpdateOrder {
    OrderWriteResult execute(long id, String expectedVersion, Map<String, ?> input);
}
