package net.einself.presswerk.order.application;

import java.util.List;

public record Dashboard(int open, int received, int cancelled, List<ReleaseMonth> months) {
    public record ReleaseMonth(String month, List<Order> orders) {}
}
