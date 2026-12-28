package net.einself.presswerk.preorder.application;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Supplier;

import static net.einself.presswerk.preorder.application.PreorderErrors.DUPLICATE;

final class PreorderWrites {
    private PreorderWrites() {}

    static PreorderWriteResult save(PreorderStore store, Supplier<PreorderWriteResult> write) {
        try {
            return store.inWriteTransaction(write);
        } catch (PreorderStore.Duplicate e) {
            return new PreorderWriteResult(null, List.of(DUPLICATE));
        }
    }

    static PreorderWriteResult saved(PreorderStore store, long id) {
        return new PreorderWriteResult(store.findById(id).orElseThrow(), List.of());
    }

    static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS);
    }
}
