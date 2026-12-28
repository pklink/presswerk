package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Map;

@PrimaryPort
public interface ValidatePreorder {
    List<FieldError> execute(Long id, Map<String, String> input);
}
