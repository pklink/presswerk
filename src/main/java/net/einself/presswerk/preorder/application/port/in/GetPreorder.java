package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Preorder;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface GetPreorder {
    Preorder execute(long id);
}
