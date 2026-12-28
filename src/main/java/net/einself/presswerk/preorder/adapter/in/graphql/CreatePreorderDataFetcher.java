package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.CreatePreorder;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

@PrimaryAdapter
@Singleton
final class CreatePreorderDataFetcher implements DataFetcher<PreorderWriteResult> {
    private final CreatePreorder createPreorder;

    CreatePreorderDataFetcher(CreatePreorder createPreorder) {
        this.createPreorder = createPreorder;
    }

    @Override
    public PreorderWriteResult get(DataFetchingEnvironment env) {
        return createPreorder.execute(env.getArgument("input"));
    }
}
