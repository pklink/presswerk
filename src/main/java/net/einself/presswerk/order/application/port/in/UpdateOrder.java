package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.order.application.OrderWriteResult;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Map;
import java.util.UUID;

@PrimaryPort
public interface UpdateOrder {
    OrderWriteResult execute(UUID id, String expectedVersion, Map<String, ?> input);
}
