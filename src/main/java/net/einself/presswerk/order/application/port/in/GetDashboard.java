package net.einself.presswerk.order.application.port.in;

import net.einself.presswerk.order.application.Dashboard;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface GetDashboard {
    Dashboard execute();
}
