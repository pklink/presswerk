package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@PrimaryPort
public interface ValidateOrder {
    List<FieldError> execute(UUID id, Map<String, ?> input);
}
