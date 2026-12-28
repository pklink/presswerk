package net.einself.presswerk.settings.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface ListAvailableCurrencies {
    List<String> execute();
}
