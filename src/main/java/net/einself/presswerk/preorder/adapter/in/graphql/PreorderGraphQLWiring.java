package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.AsyncDataFetcher;
import graphql.schema.idl.NaturalEnumValuesProvider;
import graphql.schema.idl.RuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.infrastructure.graphql.GraphQLFeature;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.concurrent.Executor;

@Singleton
class PreorderGraphQLWiring implements GraphQLFeature {
    private final GetPreorderDataFetcher getPreorder;
    private final ListPreordersDataFetcher listPreorders;
    private final GetDashboardDataFetcher getDashboard;
    private final GetQuickTargetsDataFetcher getQuickTargets;
    private final ValidatePreorderDataFetcher validatePreorder;
    private final CreatePreorderDataFetcher createPreorder;
    private final UpdatePreorderDataFetcher updatePreorder;
    private final DeletePreorderDataFetcher deletePreorder;
    private final QuickUpdatePreorderStatusDataFetcher quickUpdatePreorderStatus;

    PreorderGraphQLWiring(GetPreorderDataFetcher getPreorder, ListPreordersDataFetcher listPreorders,
                         GetDashboardDataFetcher getDashboard, GetQuickTargetsDataFetcher getQuickTargets,
                         ValidatePreorderDataFetcher validatePreorder, CreatePreorderDataFetcher createPreorder,
                         UpdatePreorderDataFetcher updatePreorder, DeletePreorderDataFetcher deletePreorder,
                         QuickUpdatePreorderStatusDataFetcher quickUpdatePreorderStatus) {
        this.getPreorder = getPreorder;
        this.listPreorders = listPreorders;
        this.getDashboard = getDashboard;
        this.getQuickTargets = getQuickTargets;
        this.validatePreorder = validatePreorder;
        this.createPreorder = createPreorder;
        this.updatePreorder = updatePreorder;
        this.deletePreorder = deletePreorder;
        this.quickUpdatePreorderStatus = quickUpdatePreorderStatus;
    }

    @Override
    public void configure(RuntimeWiring.Builder wiring, Executor executor) {
        registerEnums(wiring);
        registerQueries(wiring, executor);
        registerMutations(wiring, executor);
        registerPreorderFields(wiring);
    }

    private void registerEnums(RuntimeWiring.Builder wiring) {
        wiring.type("Status", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorder.Status.class)))
                .type("Sort", type -> type.enumValues(new NaturalEnumValuesProvider<>(PreorderSort.class)));
    }

    private void registerQueries(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Query", type -> type
                .dataFetcher("preorder", AsyncDataFetcher.async(getPreorder, executor))
                .dataFetcher("preorders", AsyncDataFetcher.async(listPreorders, executor))
                .dataFetcher("dashboard", AsyncDataFetcher.async(getDashboard, executor))
                .dataFetcher("validatePreorder", AsyncDataFetcher.async(validatePreorder, executor)));
    }

    private void registerMutations(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Mutation", type -> type
                .dataFetcher("createPreorder", AsyncDataFetcher.async(createPreorder, executor))
                .dataFetcher("updatePreorder", AsyncDataFetcher.async(updatePreorder, executor))
                .dataFetcher("deletePreorder", AsyncDataFetcher.async(deletePreorder, executor))
                .dataFetcher("quickUpdateStatus", AsyncDataFetcher.async(quickUpdatePreorderStatus, executor)));
    }

    private void registerPreorderFields(RuntimeWiring.Builder wiring) {
        wiring.type("Preorder", type -> type
                .dataFetcher("quickTargets", getQuickTargets)
                .dataFetcher("orderedAt", env -> Objects.toString(env.<Preorder>getSource().orderedAt(), null))
                .dataFetcher("releaseDate", env -> Objects.toString(env.<Preorder>getSource().releaseDate(), null))
                .dataFetcher("insertedAt", env -> env.<Preorder>getSource().insertedAt().toString())
                .dataFetcher("updatedAt", env -> env.<Preorder>getSource().updatedAt().toString())
                .dataFetcher("price", env -> {
                    BigDecimal price = env.<Preorder>getSource().price();
                    return price == null ? null : price.toPlainString();
                }));
    }
}
