package net.einself.presswerk.order.configuration;

import io.micronaut.context.annotation.Factory;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.internal.CreateOrderService;
import net.einself.presswerk.order.application.internal.DeleteOrderService;
import net.einself.presswerk.order.application.internal.GetDashboardService;
import net.einself.presswerk.order.application.internal.QuickUpdateOrderStatusService;
import net.einself.presswerk.order.application.internal.UpdateOrderService;
import net.einself.presswerk.order.application.internal.ValidateOrderService;
import net.einself.presswerk.order.application.port.in.CreateOrder;
import net.einself.presswerk.order.application.port.in.DeleteOrder;
import net.einself.presswerk.order.application.port.in.GetDashboard;
import net.einself.presswerk.order.application.port.in.GetOrder;
import net.einself.presswerk.order.application.port.in.GetQuickTargets;
import net.einself.presswerk.order.application.port.in.ListOrders;
import net.einself.presswerk.order.application.port.in.QuickUpdateOrderStatus;
import net.einself.presswerk.order.application.port.in.UpdateOrder;
import net.einself.presswerk.order.application.port.in.ValidateOrder;
import net.einself.presswerk.order.application.port.out.OrderStore;

import java.time.Clock;
import java.time.ZoneOffset;

@Factory
class OrderBeans {
    @Singleton
    Clock orderClock() {
        return Clock.tickSeconds(ZoneOffset.UTC);
    }

    @Singleton
    GetOrder getOrder(OrderStore store) {
        return id -> store.findById(id).orElse(null);
    }

    @Singleton
    ListOrders listOrders(OrderStore store) {
        return store::list;
    }

    @Singleton
    GetDashboard getDashboard(OrderStore store) {
        return new GetDashboardService(store);
    }

    @Singleton
    GetQuickTargets getQuickTargets() {
        return Order.Status::quickTargets;
    }

    @Singleton
    ValidateOrder validateOrder(OrderStore store) {
        return new ValidateOrderService(store);
    }

    @Singleton
    CreateOrder createOrder(OrderStore store) {
        return new CreateOrderService(store);
    }

    @Singleton
    UpdateOrder updateOrder(OrderStore store) {
        return new UpdateOrderService(store);
    }

    @Singleton
    DeleteOrder deleteOrder(OrderStore store) {
        return new DeleteOrderService(store);
    }

    @Singleton
    QuickUpdateOrderStatus quickUpdateOrderStatus(OrderStore store) {
        return new QuickUpdateOrderStatusService(store);
    }
}
