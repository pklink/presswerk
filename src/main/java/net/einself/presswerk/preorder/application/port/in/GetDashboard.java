package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Dashboard;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface GetDashboard {
    Dashboard execute();
}
