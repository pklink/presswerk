package net.einself.presswerk.preorder.application;

import net.einself.presswerk.FieldError;
import net.einself.presswerk.preorder.Preorder;

import java.util.List;

public record PreorderWriteResult(Preorder preorder, List<FieldError> errors) {}
