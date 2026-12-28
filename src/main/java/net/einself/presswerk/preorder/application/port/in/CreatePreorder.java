package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.PreorderWriteResult;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Map;

@PrimaryPort
public interface CreatePreorder {
    PreorderWriteResult execute(Map<String, String> input);
}
