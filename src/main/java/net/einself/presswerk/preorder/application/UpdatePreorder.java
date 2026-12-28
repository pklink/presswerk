package net.einself.presswerk.preorder.application;

import net.einself.presswerk.preorder.Preorder;

import java.util.List;
import java.util.Map;

import static net.einself.presswerk.preorder.application.PreorderErrors.NOT_FOUND;
import static net.einself.presswerk.preorder.application.PreorderErrors.STALE_EDIT;

public final class UpdatePreorder {
    private final PreorderStore store;

    public UpdatePreorder(PreorderStore store) {
        this.store = store;
    }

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
        return PreorderWrites.save(store, () -> update(id, version, draft));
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

        return store.updateDetails(id, expectedVersion, draft.applyTo(existing), PreorderWrites.now())
                ? PreorderWrites.saved(store, id)
                : new PreorderWriteResult(null, List.of(STALE_EDIT));
    }
}
