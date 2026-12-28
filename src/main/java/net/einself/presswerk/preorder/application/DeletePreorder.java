package net.einself.presswerk.preorder.application;

import net.einself.presswerk.FieldError;

import java.util.List;

public final class DeletePreorder {
    public record Result(boolean deleted, List<FieldError> errors) {}

    private final PreorderStore store;

    public DeletePreorder(PreorderStore store) {
        this.store = store;
    }

    public Result execute(long id) {
        store.deleteById(id);
        return new Result(true, List.of());
    }
}
