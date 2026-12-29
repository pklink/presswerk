package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.Dashboard;
import net.einself.presswerk.order.application.Dashboard.ReleaseMonth;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderSort;
import net.einself.presswerk.order.application.port.in.GetDashboard;
import net.einself.presswerk.order.application.port.out.OrderStore;
import org.jmolecules.architecture.hexagonal.Application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Application
public final class GetDashboardService implements GetDashboard {
    private final OrderStore store;

    public GetDashboardService(OrderStore store) {
        this.store = store;
    }

    @Override
    public Dashboard execute() {
        int open = 0;
        int received = 0;
        int cancelled = 0;
        Map<LocalDate, List<Order>> months = new LinkedHashMap<>();
        for (Order order : store.list(null, null, OrderSort.RELEASE_DATE)) {
            switch (order.status()) {
                case RECEIVED -> received++;
                case CANCELLED -> cancelled++;
                case ORDERED, SHIPPED -> {
                    open++;
                    if (order.releaseDate() != null) {
                        LocalDate month = order.releaseDate().withDayOfMonth(1);
                        months.computeIfAbsent(month, ignored -> new ArrayList<>()).add(order);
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
