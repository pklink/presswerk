package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.CreatePreorder;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;

import java.util.Map;

public final class CreatePreorderService implements CreatePreorder {
    private final PreorderStore store;

    public CreatePreorderService(PreorderStore store) {
        this.store = store;
    }

    @Override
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
