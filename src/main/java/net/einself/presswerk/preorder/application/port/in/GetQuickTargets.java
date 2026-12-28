package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Preorder;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface GetQuickTargets {
    List<Preorder.Status> execute(Preorder.Status status);
}
