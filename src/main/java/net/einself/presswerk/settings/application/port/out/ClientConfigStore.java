package net.einself.presswerk.settings.application.port.out;

import net.einself.presswerk.settings.application.ClientConfig;

import java.util.List;
import java.util.Map;

public interface ClientConfigStore {
    record Change(String key, String value, long expectedVersion) {}

    record SaveResult(Map<String, ClientConfig.Setting> settings, String staleKey) {}

    Map<String, ClientConfig.Setting> load();

    // Apply all changes and return the resulting snapshot, or roll back and report the stale key.
    SaveResult save(List<Change> changes);
}
