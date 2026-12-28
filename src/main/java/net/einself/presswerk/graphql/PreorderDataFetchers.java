package net.einself.presswerk.graphql;

import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherResult;
import graphql.schema.DataFetchingEnvironment;
import graphql.schema.idl.TypeRuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import net.einself.presswerk.preorder.Dashboard;
import net.einself.presswerk.preorder.Preorder;
import net.einself.presswerk.preorder.Preorders;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Singleton
class PreorderDataFetchers {
    private static final Preorders.WriteResult PREORDER_NOT_FOUND =
            new Preorders.WriteResult(null, List.of(Preorders.NOT_FOUND));

    private final Preorders preorders;

    PreorderDataFetchers(Preorders preorders) {
        this.preorders = preorders;
    }

    DataFetcherResult<Preorder> preorder(DataFetchingEnvironment env) throws SQLException {
        Long id = parsePreorderId(env.getArgument("id"));
        if (id == null) {
            return DataFetcherResult.<Preorder>newResult().error(GraphqlErrorBuilder.newError(env)
                    .message("Preorder not found")
                    .extensions(Map.of("code", ErrorCode.NOT_FOUND.name()))
                    .build()).build();
        }
        return DataFetcherResult.<Preorder>newResult().data(preorders.find(id)).build();
    }

    List<Preorder> preorders(DataFetchingEnvironment env) throws SQLException {
        return preorders.list(env.getArgument("q"), env.getArgument("status"), env.getArgument("sort"));
    }

    Dashboard dashboard(DataFetchingEnvironment env) throws SQLException {
        return preorders.dashboard();
    }

    List<FieldError> validatePreorder(DataFetchingEnvironment env) throws SQLException {
        String existingId = env.getArgument("id");
        Long id = existingId == null ? null : parsePreorderId(existingId);
        return existingId != null && id == null ? List.of(Preorders.NOT_FOUND)
                : preorders.validate(id, env.getArgument("input"));
    }

    Preorders.WriteResult createPreorder(DataFetchingEnvironment env) throws SQLException {
        return preorders.create(env.getArgument("input"));
    }

    Preorders.WriteResult updatePreorder(DataFetchingEnvironment env) throws SQLException {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? PREORDER_NOT_FOUND
                : preorders.update(id, env.getArgument("expectedVersion"), env.getArgument("input"));
    }

    Preorders.DeleteResult deletePreorder(DataFetchingEnvironment env) throws SQLException {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? new Preorders.DeleteResult(false, List.of(Preorders.NOT_FOUND)) : preorders.delete(id);
    }

    Preorders.WriteResult quickUpdateStatus(DataFetchingEnvironment env) throws SQLException {
        Long id = parsePreorderId(env.getArgument("id"));
        return id == null ? PREORDER_NOT_FOUND
                : preorders.quickUpdateStatus(id, env.getArgument("expectedStatus"), env.getArgument("targetStatus"));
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
