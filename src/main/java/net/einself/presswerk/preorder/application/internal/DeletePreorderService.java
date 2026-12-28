package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.port.in.DeletePreorder;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.List;

@Application
public final class DeletePreorderService implements DeletePreorder {
    private final PreorderStore store;

    public DeletePreorderService(PreorderStore store) {
        this.store = store;
    }

    @Override
    public Result execute(long id) {
        store.deleteById(id);
        return new Result(true, List.of());
    }
}
