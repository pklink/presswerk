package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherResult;
import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.port.in.GetPreorder;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.Map;

@PrimaryAdapter
@Singleton
final class GetPreorderDataFetcher implements DataFetcher<DataFetcherResult<Preorder>> {
    private final GetPreorder getPreorder;

    GetPreorderDataFetcher(GetPreorder getPreorder) {
        this.getPreorder = getPreorder;
    }

    @Override
    public DataFetcherResult<Preorder> get(DataFetchingEnvironment env) {
        Long id = PreorderGraphQLId.parse(env.getArgument("id"));
        if (id == null) {
            return DataFetcherResult.<Preorder>newResult().error(GraphqlErrorBuilder.newError(env)
                    .message("Preorder not found")
                    .extensions(Map.of("code", ErrorCode.NOT_FOUND.name()))
                    .build()).build();
        }
        return DataFetcherResult.<Preorder>newResult().data(getPreorder.execute(id)).build();
    }
}
