package net.einself.presswerk.order.adapter.in.graphql;

import graphql.schema.DataFetcher;
import graphql.schema.DataFetchingEnvironment;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.Dashboard;
import net.einself.presswerk.order.application.port.in.GetDashboard;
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
