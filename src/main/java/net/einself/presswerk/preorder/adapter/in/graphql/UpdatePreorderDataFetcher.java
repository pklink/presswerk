package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.UpdatePreorder;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

@PrimaryAdapter
@Singleton
final class UpdatePreorderDataFetcher implements DataFetcher<PreorderWriteResult> {
    private final UpdatePreorder updatePreorder;

    UpdatePreorderDataFetcher(UpdatePreorder updatePreorder) {
        this.updatePreorder = updatePreorder;
    }

    @Override
    public PreorderWriteResult get(DataFetchingEnvironment env) {
        Long id = PreorderGraphQLId.parse(env.getArgument("id"));
        return id == null ? PreorderGraphQLId.WRITE_NOT_FOUND
                : updatePreorder.execute(id, env.getArgument("expectedVersion"), env.getArgument("input"));
    }
}
