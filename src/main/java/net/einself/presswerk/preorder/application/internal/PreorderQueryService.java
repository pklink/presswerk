package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.Dashboard;
import net.einself.presswerk.preorder.application.Dashboard.ReleaseMonth;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;
import net.einself.presswerk.preorder.application.port.in.PreorderQueries;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PreorderQueryService implements PreorderQueries {
    private final PreorderStore store;

    public PreorderQueryService(PreorderStore store) {
        this.store = store;
    }

    @Override
    public Preorder get(long id) {
        return store.findById(id).orElse(null);
    }

    @Override
    public List<Preorder> list(String search, Preorder.Status status, PreorderSort sort) {
        return store.list(search, status, sort);
    }

    @Override
    public Dashboard dashboard() {
        int open = 0;
        int received = 0;
        int cancelled = 0;
        Map<LocalDate, List<Preorder>> months = new LinkedHashMap<>();
        for (Preorder preorder : store.list(null, null, PreorderSort.RELEASE_DATE)) {
            switch (preorder.status()) {
                case RECEIVED -> received++;
                case CANCELLED -> cancelled++;
                case PREORDERED, SHIPPED -> {
                    open++;
                    if (preorder.releaseDate() != null) {
                        LocalDate month = preorder.releaseDate().withDayOfMonth(1);
                        months.computeIfAbsent(month, ignored -> new ArrayList<>()).add(preorder);
                    }
                }
            }
        }
        List<ReleaseMonth> groups = months.entrySet().stream()
                .map(entry -> new ReleaseMonth(entry.getKey().toString(), entry.getValue()))
                .toList();
        return new Dashboard(open, received, cancelled, groups);
    }

    @Override
    public List<Preorder.Status> quickTargets(Preorder.Status status) {
        return status.quickTargets();
    }
}
