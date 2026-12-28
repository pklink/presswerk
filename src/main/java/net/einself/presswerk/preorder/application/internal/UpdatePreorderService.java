package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.UpdatePreorder;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;
import java.util.Map;

import static net.einself.presswerk.preorder.application.internal.PreorderErrors.NOT_FOUND;
import static net.einself.presswerk.preorder.application.internal.PreorderErrors.STALE_EDIT;

@Application
public final class UpdatePreorderService implements UpdatePreorder {
    private final PreorderStore store;

    public UpdatePreorderService(PreorderStore store) {
        this.store = store;
    }

    @Override
    public PreorderWriteResult execute(long id, String expectedVersion, Map<String, String> input) {
        long version;
        try {
            version = Long.parseLong(expectedVersion);
        } catch (NumberFormatException e) {
            return new PreorderWriteResult(null, List.of(STALE_EDIT));
        }
        PreorderDraft draft = PreorderDraft.parse(input, false);
        if (!draft.errors().isEmpty()) {
            return new PreorderWriteResult(null, draft.errors());
        }
        return PreorderWriteOperation.execute(store, () -> update(id, version, draft));
    }

    private PreorderWriteResult update(long id, long expectedVersion, PreorderDraft draft) {
        Preorder existing = store.findById(id).orElse(null);
        if (existing == null) {
            return new PreorderWriteResult(null, List.of(NOT_FOUND));
        }
        if (existing.version() != expectedVersion) {
            return new PreorderWriteResult(null, List.of(STALE_EDIT));
        }
        if (draft.suppliedFields().isEmpty()) {
            return new PreorderWriteResult(existing, List.of());
        }

        if (!store.updateDetails(id, expectedVersion, draft.applyTo(existing))) {
            return new PreorderWriteResult(null, List.of(STALE_EDIT));
        }
        return new PreorderWriteResult(store.findById(id).orElseThrow(), List.of());
    }
}
