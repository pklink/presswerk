package net.einself.presswerk.preorder.application;

import net.einself.presswerk.FieldError;
import net.einself.presswerk.preorder.Preorder;
import net.einself.presswerk.preorder.application.PreorderStore.Details;

import java.util.List;
import java.util.Map;

import static net.einself.presswerk.preorder.application.PreorderErrors.DUPLICATE;
import static net.einself.presswerk.preorder.application.PreorderErrors.NOT_FOUND;

public final class ValidatePreorder {
    private final PreorderStore store;

    public ValidatePreorder(PreorderStore store) {
        this.store = store;
    }

    public List<FieldError> execute(Long id, Map<String, String> input) {
        PreorderDraft draft = PreorderDraft.parse(input, id == null);
        if (!draft.errors().isEmpty()) {
            return draft.errors();
        }
        Preorder existing = id == null ? null : store.findById(id).orElse(null);
        if (id != null && existing == null) {
            return List.of(NOT_FOUND);
        }
        Details details = existing == null ? draft.details() : draft.applyTo(existing);
        return store.duplicate(id, details.artist(), details.album()) ? List.of(DUPLICATE) : List.of();
    }
}
