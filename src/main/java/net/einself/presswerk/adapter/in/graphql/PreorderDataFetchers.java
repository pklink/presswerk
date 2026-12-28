package net.einself.presswerk.adapter.in.graphql;

import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherResult;
import graphql.schema.DataFetchingEnvironment;
import graphql.schema.idl.TypeRuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import net.einself.presswerk.preorder.Preorder;
import net.einself.presswerk.preorder.application.CreatePreorder;
import net.einself.presswerk.preorder.application.Dashboard;
import net.einself.presswerk.preorder.application.DeletePreorder;
import net.einself.presswerk.preorder.application.PreorderQueries;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.QuickUpdatePreorderStatus;
import net.einself.presswerk.preorder.application.UpdatePreorder;
import net.einself.presswerk.preorder.application.ValidatePreorder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static net.einself.presswerk.preorder.application.PreorderErrors.NOT_FOUND;

@Singleton
class PreorderDataFetchers {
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

    DataFetcherResult<Preorder> preorder(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        if (id == null) {
            return DataFetcherResult.<Preorder>newResult().error(GraphqlErrorBuilder.newError(env)
                    .message("Preorder not found")
                    .extensions(Map.of("code", ErrorCode.NOT_FOUND.name()))
                    .build()).build();
        }
        return DataFetcherResult.<Preorder>newResult().data(queries.get(id)).build();
    }

    List<Preorder> preorders(DataFetchingEnvironment env) {
        return queries.list(env.getArgument("q"), env.getArgument("status"), env.getArgument("sort"));
    }

    Dashboard dashboard(DataFetchingEnvironment env) {
        return queries.dashboard();
    }

    List<FieldError> validatePreorder(DataFetchingEnvironment env) {
        String existingId = env.getArgument("id");
        Long id = existingId == null ? null : parsePreorderId(existingId);
        return existingId != null && id == null ? List.of(NOT_FOUND)
                : validatePreorder.execute(id, env.getArgument("input"));
    }

    PreorderWriteResult createPreorder(DataFetchingEnvironment env) {
        return createPreorder.execute(env.getArgument("input"));
    }

    PreorderWriteResult updatePreorder(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? PREORDER_NOT_FOUND
                : updatePreorder.execute(id, env.getArgument("expectedVersion"), env.getArgument("input"));
    }

    DeletePreorder.Result deletePreorder(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? new DeletePreorder.Result(false, List.of(NOT_FOUND)) : deletePreorder.execute(id);
    }

    PreorderWriteResult quickUpdateStatus(DataFetchingEnvironment env) {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? PREORDER_NOT_FOUND
                : quickUpdatePreorderStatus.execute(id, env.getArgument("expectedStatus"), env.getArgument("targetStatus"));
    }

    TypeRuntimeWiring.Builder fields(TypeRuntimeWiring.Builder type) {
        return type
                .dataFetcher("quickTargets", env -> env.<Preorder>getSource().status().quickTargets())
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
