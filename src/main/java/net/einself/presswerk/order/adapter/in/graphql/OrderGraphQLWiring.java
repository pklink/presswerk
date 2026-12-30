package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.AsyncDataFetcher;
import graphql.schema.idl.NaturalEnumValuesProvider;
import graphql.schema.idl.RuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.infrastructure.graphql.GraphQLFeature;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderSort;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.concurrent.Executor;

@Singleton
class OrderGraphQLWiring implements GraphQLFeature {
    private final GetOrderDataFetcher getOrder;
    private final ListOrdersDataFetcher listOrders;
    private final GetDashboardDataFetcher getDashboard;
    private final GetQuickTargetsDataFetcher getQuickTargets;
    private final ValidateOrderDataFetcher validateOrder;
    private final CreateOrderDataFetcher createOrder;
    private final UpdateOrderDataFetcher updateOrder;
    private final DeleteOrderDataFetcher deleteOrder;
    private final QuickUpdateOrderStatusDataFetcher quickUpdateOrderStatus;

    OrderGraphQLWiring(GetOrderDataFetcher getOrder, ListOrdersDataFetcher listOrders,
                         GetDashboardDataFetcher getDashboard, GetQuickTargetsDataFetcher getQuickTargets,
                         ValidateOrderDataFetcher validateOrder, CreateOrderDataFetcher createOrder,
                         UpdateOrderDataFetcher updateOrder, DeleteOrderDataFetcher deleteOrder,
                         QuickUpdateOrderStatusDataFetcher quickUpdateOrderStatus) {
        this.getOrder = getOrder;
        this.listOrders = listOrders;
        this.getDashboard = getDashboard;
        this.getQuickTargets = getQuickTargets;
        this.validateOrder = validateOrder;
        this.createOrder = createOrder;
        this.updateOrder = updateOrder;
        this.deleteOrder = deleteOrder;
        this.quickUpdateOrderStatus = quickUpdateOrderStatus;
    }

    @Override
    public void configure(RuntimeWiring.Builder wiring, Executor executor) {
        registerEnums(wiring);
        registerQueries(wiring, executor);
        registerMutations(wiring, executor);
        registerOrderFields(wiring);
    }

    private void registerEnums(RuntimeWiring.Builder wiring) {
        wiring.type("Status", type -> type.enumValues(new NaturalEnumValuesProvider<>(Order.Status.class)))
                .type("OrderFormat", type -> type.enumValues(new NaturalEnumValuesProvider<>(Order.Format.class)))
                .type("Sort", type -> type.enumValues(new NaturalEnumValuesProvider<>(OrderSort.class)));
    }

    private void registerQueries(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Query", type -> type
                .dataFetcher("order", AsyncDataFetcher.async(getOrder, executor))
                .dataFetcher("orders", AsyncDataFetcher.async(listOrders, executor))
                .dataFetcher("dashboard", AsyncDataFetcher.async(getDashboard, executor))
                .dataFetcher("validateOrder", AsyncDataFetcher.async(validateOrder, executor)));
    }

    private void registerMutations(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Mutation", type -> type
                .dataFetcher("createOrder", AsyncDataFetcher.async(createOrder, executor))
                .dataFetcher("updateOrder", AsyncDataFetcher.async(updateOrder, executor))
                .dataFetcher("deleteOrder", AsyncDataFetcher.async(deleteOrder, executor))
                .dataFetcher("quickUpdateStatus", AsyncDataFetcher.async(quickUpdateOrderStatus, executor)));
    }

    private void registerOrderFields(RuntimeWiring.Builder wiring) {
        wiring.type("Order", type -> type
                .dataFetcher("id", env -> env.<Order>getSource().id().toString())
                .dataFetcher("quickTargets", getQuickTargets)
                .dataFetcher("orderedAt", env -> Objects.toString(env.<Order>getSource().orderedAt(), null))
                .dataFetcher("releaseDate", env -> Objects.toString(env.<Order>getSource().releaseDate(), null))
                .dataFetcher("insertedAt", env -> env.<Order>getSource().insertedAt().toString())
                .dataFetcher("updatedAt", env -> env.<Order>getSource().updatedAt().toString())
                .dataFetcher("price", env -> {
                    BigDecimal price = env.<Order>getSource().price();
                    return price == null ? null : price.stripTrailingZeros().toPlainString();
                }));
    }
}
