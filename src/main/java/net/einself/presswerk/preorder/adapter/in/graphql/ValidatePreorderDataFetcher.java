package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.port.in.ValidatePreorder;
import net.einself.presswerk.shared.application.FieldError;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

import java.util.List;

@PrimaryAdapter
@Singleton
final class ValidatePreorderDataFetcher implements DataFetcher<List<FieldError>> {
    private final ValidatePreorder validatePreorder;

    ValidatePreorderDataFetcher(ValidatePreorder validatePreorder) {
        this.validatePreorder = validatePreorder;
    }

    @Override
    public List<FieldError> get(DataFetchingEnvironment env) {
        String existingId = env.getArgument("id");
        Long id = existingId == null ? null : PreorderGraphQLId.parse(existingId);
        return existingId != null && id == null ? List.of(PreorderGraphQLId.NOT_FOUND)
                : validatePreorder.execute(id, env.getArgument("input"));
    }
}
