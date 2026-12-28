package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.shared.application.FieldError;

import java.util.List;
import java.util.Map;

public interface ValidatePreorder {
    List<FieldError> execute(Long id, Map<String, String> input);
}
