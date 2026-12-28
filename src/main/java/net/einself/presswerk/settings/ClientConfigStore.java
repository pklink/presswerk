package net.einself.presswerk.settings;

import java.util.List;
import java.util.Map;

public interface ClientConfigStore {
    record SaveResult(Map<String, ClientConfig.Setting> settings, String staleKey) {}

    Map<String, ClientConfig.Setting> load();

    // Apply all changes and return the resulting snapshot, or roll back and report the stale key.
    SaveResult save(List<ClientConfig.Change> changes);
}
