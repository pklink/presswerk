package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.port.in.ValidatePreorder;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;
import net.einself.presswerk.preorder.application.port.out.PreorderStore.Details;
import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.Map;

import static net.einself.presswerk.preorder.application.internal.PreorderErrors.DUPLICATE;
import static net.einself.presswerk.preorder.application.internal.PreorderErrors.NOT_FOUND;

@Application
public final class ValidatePreorderService implements ValidatePreorder {
    private final PreorderStore store;

    public ValidatePreorderService(PreorderStore store) {
        this.store = store;
    }

    @Override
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
