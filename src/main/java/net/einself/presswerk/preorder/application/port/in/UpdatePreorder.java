package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.PreorderWriteResult;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Map;

@PrimaryPort
public interface UpdatePreorder {
    PreorderWriteResult execute(long id, String expectedVersion, Map<String, String> input);
}
