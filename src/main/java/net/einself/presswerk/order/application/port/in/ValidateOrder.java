package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Map;

@PrimaryPort
public interface ValidateOrder {
    List<FieldError> execute(Long id, Map<String, ?> input);
}
