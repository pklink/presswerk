package net.einself.presswerk.settings.application.port.in;

import net.einself.presswerk.settings.application.ClientConfig;

public interface SaveClientConfig {
    record Edit(String value, String expectedVersion) {}

    ClientConfig.WriteResult execute(Edit language, Edit currency);
}
