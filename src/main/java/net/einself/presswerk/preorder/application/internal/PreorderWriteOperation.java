package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;

import java.util.List;
import java.util.function.Supplier;

import static net.einself.presswerk.preorder.application.internal.PreorderErrors.DUPLICATE;

final class PreorderWriteOperation {
    private PreorderWriteOperation() {}

    static PreorderWriteResult execute(PreorderStore store, Supplier<PreorderWriteResult> write) {
        try {
            return store.inWriteTransaction(write);
        } catch (PreorderStore.Duplicate e) {
            return new PreorderWriteResult(null, List.of(DUPLICATE));
        }
    }
}
