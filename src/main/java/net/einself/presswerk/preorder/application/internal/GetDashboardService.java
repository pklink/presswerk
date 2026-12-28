package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.Dashboard;
import net.einself.presswerk.preorder.application.Dashboard.ReleaseMonth;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;
import net.einself.presswerk.preorder.application.port.in.GetDashboard;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;
import org.jmolecules.architecture.hexagonal.Application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Application
public final class GetDashboardService implements GetDashboard {
    private final PreorderStore store;

    public GetDashboardService(PreorderStore store) {
        this.store = store;
    }

    @Override
    public Dashboard execute() {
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
}
