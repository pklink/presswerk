package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.port.in.DeletePreorder;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.List;

@PrimaryAdapter
@Singleton
final class DeletePreorderDataFetcher implements DataFetcher<DeletePreorder.Result> {
    private final DeletePreorder deletePreorder;

    DeletePreorderDataFetcher(DeletePreorder deletePreorder) {
        this.deletePreorder = deletePreorder;
    }

    @Override
    public DeletePreorder.Result get(DataFetchingEnvironment env) {
        Long id = PreorderGraphQLId.parse(env.getArgument("id"));
        return id == null ? new DeletePreorder.Result(false, List.of(PreorderGraphQLId.NOT_FOUND))
                : deletePreorder.execute(id);
    }
}
