package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.QuickUpdatePreorderStatus;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;

import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.STATUS;

@Application
public final class QuickUpdatePreorderStatusService implements QuickUpdatePreorderStatus {
    private final PreorderStore store;

    public QuickUpdatePreorderStatusService(PreorderStore store) {
        this.store = store;
    }

    @Override
    public PreorderWriteResult execute(long id, Preorder.Status expected, Preorder.Status target) {
        if (!expected.quickTargets().contains(target)) {
            return new PreorderWriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.INVALID_TRANSITION)));
        }
        return PreorderWriteOperation.execute(store, () -> {
            if (!store.updateStatus(id, expected, target)) {
                return new PreorderWriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.CONFLICT)));
            }
            return new PreorderWriteResult(store.findById(id).orElseThrow(), List.of());
        });
    }
}
