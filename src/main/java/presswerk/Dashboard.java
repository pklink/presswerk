package presswerk;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public record Dashboard(int open, int received, int cancelled, List<ReleaseMonth> months) {
    public record ReleaseMonth(String month, List<Preorder> preorders) {}

    static Dashboard fromReleaseOrder(List<Preorder> preorders) {
        int open = 0;
        int received = 0;
        int cancelled = 0;
        var months = new LinkedHashMap<LocalDate, List<Preorder>>();
        for (Preorder preorder : preorders) {
            switch (preorder.status()) {
                case RECEIVED -> received++;
                case CANCELLED -> cancelled++;
                case PREORDERED, SHIPPED -> {
                    open++;
                    if (preorder.releaseDate() != null) {
                        var month = preorder.releaseDate().withDayOfMonth(1);
                        months.computeIfAbsent(month, ignored -> new ArrayList<>()).add(preorder);
                    }
                }
            }
        }
        var groups = months.entrySet().stream()
                .map(entry -> new ReleaseMonth(entry.getKey().toString(), entry.getValue()))
                .toList();
        return new Dashboard(open, received, cancelled, groups);
    }
}
