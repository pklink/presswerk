package net.einself.presswerk.preorder.application;

import net.einself.presswerk.preorder.Preorder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record Dashboard(int open, int received, int cancelled, List<ReleaseMonth> months) {
    public record ReleaseMonth(String month, List<Preorder> preorders) {}

    static Dashboard fromReleaseOrder(List<Preorder> preorders) {
        int open = 0;
        int received = 0;
        int cancelled = 0;
        Map<LocalDate, List<Preorder>> months = new LinkedHashMap<>();
        for (Preorder preorder : preorders) {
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
