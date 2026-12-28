package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.shared.application.FieldError;

import java.util.List;

public interface DeletePreorder {
    record Result(boolean deleted, List<FieldError> errors) {}

    Result execute(long id);
}
