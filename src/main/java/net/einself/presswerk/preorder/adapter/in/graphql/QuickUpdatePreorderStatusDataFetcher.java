package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.preorder.application.port.in.QuickUpdatePreorderStatus;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

@PrimaryAdapter
@Singleton
final class QuickUpdatePreorderStatusDataFetcher implements DataFetcher<PreorderWriteResult> {
    private final QuickUpdatePreorderStatus quickUpdatePreorderStatus;

    QuickUpdatePreorderStatusDataFetcher(QuickUpdatePreorderStatus quickUpdatePreorderStatus) {
        this.quickUpdatePreorderStatus = quickUpdatePreorderStatus;
    }

    @Override
    public PreorderWriteResult get(DataFetchingEnvironment env) {
        Long id = PreorderGraphQLId.parse(env.getArgument("id"));
        return id == null ? PreorderGraphQLId.WRITE_NOT_FOUND
                : quickUpdatePreorderStatus.execute(id, env.getArgument("expectedStatus"), env.getArgument("targetStatus"));
    }
}
