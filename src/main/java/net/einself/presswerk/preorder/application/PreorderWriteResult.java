package net.einself.presswerk.preorder.application;

import net.einself.presswerk.shared.application.FieldError;

import java.util.List;

public record PreorderWriteResult(Preorder preorder, List<FieldError> errors) {}
