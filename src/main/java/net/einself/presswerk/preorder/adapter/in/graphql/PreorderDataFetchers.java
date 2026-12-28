package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherResult;
import graphql.schema.AsyncDataFetcher;
import graphql.schema.DataFetchingEnvironment;
import graphql.schema.idl.NaturalEnumValuesProvider;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.TypeRuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.infrastructure.graphql.GraphQLFeature;
import net.einself.presswerk.preorder.application.Dashboard;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.CreatePreorder;
import net.einself.presswerk.preorder.application.port.in.DeletePreorder;
import net.einself.presswerk.preorder.application.port.in.PreorderQueries;
import net.einself.presswerk.preorder.application.port.in.QuickUpdatePreorderStatus;
import net.einself.presswerk.preorder.application.port.in.UpdatePreorder;
import net.einself.presswerk.preorder.application.port.in.ValidatePreorder;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;

@Singleton
class PreorderDataFetchers implements GraphQLFeature {
    private static final FieldError NOT_FOUND = new FieldError("id", ErrorCode.NOT_FOUND);
    private static final PreorderWriteResult PREORDER_NOT_FOUND = new PreorderWriteResult(null, List.of(NOT_FOUND));

    private final PreorderQueries queries;
    private final ValidatePreorder validatePreorder;
    private final CreatePreorder createPreorder;
    private final UpdatePreorder updatePreorder;
    private final DeletePreorder deletePreorder;
    private final QuickUpdatePreorderStatus quickUpdatePreorderStatus;

    PreorderDataFetchers(PreorderQueries queries, ValidatePreorder validatePreorder,
                         CreatePreorder createPreorder, UpdatePreorder updatePreorder,
                         DeletePreorder deletePreorder, QuickUpdatePreorderStatus quickUpdatePreorderStatus) {
        this.queries = queries;
        this.validatePreorder = validatePreorder;
        this.createPreorder = createPreorder;
        this.updatePreorder = updatePreorder;
        this.deletePreorder = deletePreorder;
        this.quickUpdatePreorderStatus = quickUpdatePreorderStatus;
    }

    @Override
    public void configure(RuntimeWiring.Builder wiring, Executor executor) {
        wiring.type("Status", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorder.Status.class)))
                .type("Sort", type -> type.enumValues(new NaturalEnumValuesProvider<>(PreorderSort.class)))
                .type("Query", type -> type
                        .dataFetcher("preorder", AsyncDataFetcher.async(this::preorder, executor))
                        .dataFetcher("preorders", AsyncDataFetcher.async(this::preorders, executor))
                        .dataFetcher("dashboard", AsyncDataFetcher.async(this::dashboard, executor))
                        .dataFetcher("validatePreorder", AsyncDataFetcher.async(this::validatePreorder, executor)))
                .type("Mutation", type -> type
                        .dataFetcher("createPreorder", AsyncDataFetcher.async(this::createPreorder, executor))
                        .dataFetcher("updatePreorder", AsyncDataFetcher.async(this::updatePreorder, executor))
                        .dataFetcher("deletePreorder", AsyncDataFetcher.async(this::deletePreorder, executor))
                        .dataFetcher("quickUpdateStatus", AsyncDataFetcher.async(this::quickUpdateStatus, executor)))
                .type("Preorder", this::fields);
    }

    private DataFetcherResult<Preorder> preorder(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        if (id == null) {
            return DataFetcherResult.<Preorder>newResult().error(GraphqlErrorBuilder.newError(env)
                    .message("Preorder not found")
                    .extensions(Map.of("code", ErrorCode.NOT_FOUND.name()))
                    .build()).build();
        }
        return DataFetcherResult.<Preorder>newResult().data(queries.get(id)).build();
    }

    private List<Preorder> preorders(DataFetchingEnvironment env) {
        return queries.list(env.getArgument("q"), env.getArgument("status"), env.getArgument("sort"));
    }

    private Dashboard dashboard(DataFetchingEnvironment env) {
        return queries.dashboard();
    }

    private List<FieldError> validatePreorder(DataFetchingEnvironment env) {
        String existingId = env.getArgument("id");
        Long id = existingId == null ? null : parsePreorderId(existingId);
        return existingId != null && id == null ? List.of(NOT_FOUND)
                : validatePreorder.execute(id, env.getArgument("input"));
    }

    private PreorderWriteResult createPreorder(DataFetchingEnvironment env) {
        return createPreorder.execute(env.getArgument("input"));
    }

    private PreorderWriteResult updatePreorder(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? PREORDER_NOT_FOUND
                : updatePreorder.execute(id, env.getArgument("expectedVersion"), env.getArgument("input"));
    }

    private DeletePreorder.Result deletePreorder(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? new DeletePreorder.Result(false, List.of(NOT_FOUND)) : deletePreorder.execute(id);
    }

    private PreorderWriteResult quickUpdateStatus(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? PREORDER_NOT_FOUND
                : quickUpdatePreorderStatus.execute(id, env.getArgument("expectedStatus"), env.getArgument("targetStatus"));
    }

    private TypeRuntimeWiring.Builder fields(TypeRuntimeWiring.Builder type) {
        return type
                .dataFetcher("quickTargets", env -> queries.quickTargets(env.<Preorder>getSource().status()))
                .dataFetcher("orderedAt", env -> Objects.toString(env.<Preorder>getSource().orderedAt(), null))
                .dataFetcher("releaseDate", env -> Objects.toString(env.<Preorder>getSource().releaseDate(), null))
                .dataFetcher("insertedAt", env -> env.<Preorder>getSource().insertedAt().toString())
                .dataFetcher("updatedAt", env -> env.<Preorder>getSource().updatedAt().toString())
                .dataFetcher("price", env -> {
                    BigDecimal price = env.<Preorder>getSource().price();
                    return price == null ? null : price.toPlainString();
                });
    }

    private static Long parsePreorderId(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
