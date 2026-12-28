package net.einself.presswerk.preorder.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.Dashboard;
import net.einself.presswerk.preorder.application.port.in.GetDashboard;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;

@PrimaryAdapter
@Singleton
final class GetDashboardDataFetcher implements DataFetcher<Dashboard> {
    private final GetDashboard getDashboard;

    GetDashboardDataFetcher(GetDashboard getDashboard) {
        this.getDashboard = getDashboard;
    }

    @Override
    public Dashboard get(DataFetchingEnvironment env) {
        return getDashboard.execute();
    }
}
