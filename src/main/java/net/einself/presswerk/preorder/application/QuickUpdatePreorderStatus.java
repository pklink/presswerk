package net.einself.presswerk.preorder.application;

import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import net.einself.presswerk.preorder.Preorder;

import java.util.List;

import static net.einself.presswerk.preorder.application.PreorderDraft.Field.STATUS;

public final class QuickUpdatePreorderStatus {
    private final PreorderStore store;

    public QuickUpdatePreorderStatus(PreorderStore store) {
        this.store = store;
    }

    public PreorderWriteResult execute(long id, Preorder.Status expected, Preorder.Status target) {
        if (!expected.quickTargets().contains(target)) {
            return new PreorderWriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.INVALID_TRANSITION)));
        }
        return store.inWriteTransaction(() -> store.updateStatus(id, expected, target, PreorderWrites.now())
                ? PreorderWrites.saved(store, id)
                : new PreorderWriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.CONFLICT))));
    }
}
