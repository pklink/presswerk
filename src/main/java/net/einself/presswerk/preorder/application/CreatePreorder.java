package net.einself.presswerk.preorder.application;

import java.util.Map;

public final class CreatePreorder {
    private final PreorderStore store;

    public CreatePreorder(PreorderStore store) {
        this.store = store;
    }

    public PreorderWriteResult execute(Map<String, String> input) {
        PreorderDraft draft = PreorderDraft.parse(input, true);
        if (!draft.errors().isEmpty()) {
            return new PreorderWriteResult(null, draft.errors());
        }

        return PreorderWrites.save(store, () -> {
            long id = store.insert(draft.details(), PreorderWrites.now());
            return PreorderWrites.saved(store, id);
        });
    }
}
