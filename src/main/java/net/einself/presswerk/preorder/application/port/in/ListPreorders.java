package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface ListPreorders {
    List<Preorder> execute(String search, Preorder.Status status, PreorderSort sort);
}
