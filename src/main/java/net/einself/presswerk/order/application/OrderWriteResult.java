package net.einself.presswerk.order.application;

import net.einself.presswerk.shared.application.FieldError;

import java.util.List;

public record OrderWriteResult(Order order, List<FieldError> errors) {}
