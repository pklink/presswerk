package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface DeletePreorder {
    record Result(boolean deleted, List<FieldError> errors) {}

    Result execute(long id);
}
