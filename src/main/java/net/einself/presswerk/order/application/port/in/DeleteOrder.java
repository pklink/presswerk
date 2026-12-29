package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.UUID;

@PrimaryPort
public interface DeleteOrder {
    record Result(boolean deleted, List<FieldError> errors) {}

    Result execute(UUID id);
}
