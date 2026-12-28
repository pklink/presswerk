package net.einself.presswerk.settings.application.port.in;

import net.einself.presswerk.settings.application.ClientConfig;

import java.util.List;

public interface GetClientConfig {
    ClientConfig execute();

    List<String> availableCurrencies();
}
