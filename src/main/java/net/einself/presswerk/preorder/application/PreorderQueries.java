package net.einself.presswerk.preorder.application;

import net.einself.presswerk.preorder.Preorder;

import java.util.List;

public final class PreorderQueries {
    private final PreorderStore store;

    public PreorderQueries(PreorderStore store) {
        this.store = store;
    }

    public Preorder get(long id) {
        return store.findById(id).orElse(null);
    }

    public List<Preorder> list(String search, Preorder.Status status, PreorderSort sort) {
        return store.list(search, status, sort);
    }

    public Dashboard dashboard() {
        return Dashboard.fromReleaseOrder(store.list(null, null, PreorderSort.RELEASE_DATE));
    }
}
